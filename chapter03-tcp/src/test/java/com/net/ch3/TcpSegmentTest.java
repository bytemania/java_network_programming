package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TcpSegmentTest {

    @Test
    void synSegmentHasExpectedFieldsAndValidChecksums() {
        byte[] segment = TcpSegment.tcp(TcpSegment.CLIENT, TcpSegment.SERVER,
                49194, 7070, 0x1f3a2b4cL, 0, TcpSegment.SYN, 65535,
                TcpSegment.synOptions(12345, 0), new byte[0]);
        ByteBuffer b = ByteBuffer.wrap(segment);

        assertThat(segment).hasSize(44);
        assertThat(b.getShort(0) & 0xffff).isEqualTo(49194);
        assertThat(b.getShort(2) & 0xffff).isEqualTo(7070);
        assertThat(Integer.toUnsignedLong(b.getInt(4))).isEqualTo(523_905_868L);
        assertThat(b.get(12) >> 4 & 0x0f).isEqualTo(11);
        assertThat(b.get(13) & 0xff).isEqualTo(TcpSegment.SYN);
        assertThat(b.getShort(14) & 0xffff).isEqualTo(65535);
        assertThat(b.getShort(16) & 0xffff).isEqualTo(0xf421);

        // RFC 1071: checksum over pseudo-header + segment (with checksum) must be 0
        ByteBuffer pseudo = ByteBuffer.allocate(12 + segment.length)
                .put(TcpSegment.CLIENT).put(TcpSegment.SERVER)
                .put((byte) 0).put((byte) 6)
                .putShort((short) segment.length).put(segment);
        assertThat(TcpSegment.checksum(pseudo.array())).isZero();

        byte[] packet = TcpSegment.ip(TcpSegment.CLIENT, TcpSegment.SERVER, segment);
        assertThat(packet).hasSize(64);
        assertThat(TcpSegment.checksum(Arrays.copyOf(packet, 20))).isZero();
    }

    @Test
    void writesValidRawIpv4Pcap(@TempDir Path dir) throws Exception {
        Path pcap = dir.resolve("handshake.pcap");
        byte[] packet = TcpSegment.ip(TcpSegment.CLIENT, TcpSegment.SERVER,
                TcpSegment.tcp(TcpSegment.CLIENT, TcpSegment.SERVER,
                        49194, 7070, 0x1f3a2b4cL, 0, TcpSegment.SYN, 65535,
                        TcpSegment.synOptions(12345, 0), new byte[0]));
        TcpSegment.writePcap(pcap, List.of(packet));

        byte[] raw = Files.readAllBytes(pcap);
        ByteBuffer header = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        assertThat(header.getInt(0)).isEqualTo(0xa1b2c3d4);
        assertThat(header.getShort(4)).isEqualTo((short) 2);
        assertThat(header.getShort(6)).isEqualTo((short) 4);
        assertThat(header.getInt(20)).isEqualTo(101);
        assertThat(raw).hasSize(24 + 16 + packet.length);

        String dump = TcpSegment.tcpdump(pcap);
        assertThat(dump)
                .contains("192.0.2.10.49194 > 198.51.100.20.7070")
                .contains("Flags [S]")
                .contains("mss 1460")
                .contains("wscale 6")
                .contains("sackOK");
    }
}
