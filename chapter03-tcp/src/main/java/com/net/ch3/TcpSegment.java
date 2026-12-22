package com.net.ch3;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

/** Builds a TCP connection segment by segment, decodes it, and saves it as pcap. */
public class TcpSegment {

    static final int FIN = 0x01, SYN = 0x02, RST = 0x04, PSH = 0x08, ACK = 0x10;
    static final byte[] CLIENT = {(byte) 192, 0, 2, 10};      // RFC 5737 addresses
    static final byte[] SERVER = {(byte) 198, 51, 100, 20};

    static void main(String[] args) throws IOException {
        long c = 0x1f3a2b4cL, s = 0x9b0e7d11L;            // the two ISNs
        byte[] data = "hello\n".getBytes(StandardCharsets.US_ASCII);
        List<byte[]> packets = new ArrayList<>();
        packets.add(ip(CLIENT, SERVER, tcp(CLIENT, SERVER, 49194, 7070, c, 0,
                SYN, 65535, synOptions(12345, 0), new byte[0])));
        packets.add(ip(SERVER, CLIENT, tcp(SERVER, CLIENT, 7070, 49194, s, c + 1,
                SYN | ACK, 65535, synOptions(67890, 12345), new byte[0])));
        packets.add(ip(CLIENT, SERVER, tcp(CLIENT, SERVER, 49194, 7070, c + 1, s + 1,
                ACK, 2058, timestamps(12346, 67890), new byte[0])));
        packets.add(ip(CLIENT, SERVER, tcp(CLIENT, SERVER, 49194, 7070, c + 1, s + 1,
                PSH | ACK, 2058, timestamps(12346, 67890), data)));
        packets.add(ip(SERVER, CLIENT, tcp(SERVER, CLIENT, 7070, 49194, s + 1, c + 7,
                ACK, 2058, timestamps(67891, 12346), new byte[0])));
        packets.add(ip(CLIENT, SERVER, tcp(CLIENT, SERVER, 49194, 7070, c + 7, s + 1,
                FIN | ACK, 2058, timestamps(12347, 67891), new byte[0])));
        packets.add(ip(SERVER, CLIENT, tcp(SERVER, CLIENT, 7070, 49194, s + 1, c + 8,
                FIN | ACK, 2058, timestamps(67892, 12347), new byte[0])));
        packets.add(ip(CLIENT, SERVER, tcp(CLIENT, SERVER, 49194, 7070, c + 8, s + 2,
                ACK, 2058, timestamps(12348, 67892), new byte[0])));

        byte[] syn = packets.getFirst();
        IO.println("SYN segment (" + (syn.length - 20) + " bytes after the "
                + "20-byte IPv4 header):");
        for (int i = 20; i < syn.length; i += 16) {
            IO.println("  " + HexFormat.ofDelimiter(" ")
                    .formatHex(syn, i, Math.min(i + 16, syn.length)));
        }
        decode(ByteBuffer.wrap(syn, 20, syn.length - 20).slice());
        Path pcap = Path.of(args.length > 0 ? args[0] : "handshake.pcap");
        writePcap(pcap, packets);
        IO.println("\ntcpdump -r " + pcap + " -n:");
        IO.println(tcpdump(pcap));
    }

    /** The options of a SYN: MSS, window scale, timestamps, SACK permitted. */
    static byte[] synOptions(int tsval, int tsecr) {
        ByteBuffer b = ByteBuffer.allocate(24);
        b.put(new byte[] {2, 4, 0x05, (byte) 0xb4});       // MSS 1460
        b.put(new byte[] {1, 3, 3, 6});                    // NOP, window scale 6
        b.put(timestamps(tsval, tsecr));                   // NOP, NOP, timestamps
        b.put(new byte[] {4, 2, 0, 0});                    // SACK permitted, EOL
        return b.array();
    }

    /** NOP, NOP and the timestamps option, which every later segment carries. */
    static byte[] timestamps(int tsval, int tsecr) {
        return ByteBuffer.allocate(12).put((byte) 1).put((byte) 1).put((byte) 8)
                .put((byte) 10).putInt(tsval).putInt(tsecr).array();
    }

    /** Builds a TCP header with options, followed by the data. */
    static byte[] tcp(byte[] src, byte[] dst, int sport, int dport, long seq,
            long ack, int flags, int window, byte[] options, byte[] data) {
        int headerLength = 20 + options.length;           // a multiple of 4
        ByteBuffer b = ByteBuffer.allocate(headerLength + data.length);
        b.putShort((short) sport).putShort((short) dport);
        b.putInt((int) seq).putInt((int) ack);
        b.put((byte) (headerLength / 4 << 4));             // data offset, reserved
        b.put((byte) flags).putShort((short) window);
        b.putShort((short) 0).putShort((short) 0);         // checksum, urgent ptr
        b.put(options).put(data);
        ByteBuffer pseudo = ByteBuffer.allocate(12 + b.capacity());
        pseudo.put(src).put(dst).put((byte) 0).put((byte) 6)    // zero, PTCL
                .putShort((short) b.capacity()).put(b.array());  // TCP length
        b.putShort(16, checksum(pseudo.array()));
        return b.array();
    }

    /** Puts a TCP segment in a 20-byte IPv4 header. */
    static byte[] ip(byte[] src, byte[] dst, byte[] segment) {
        ByteBuffer b = ByteBuffer.allocate(20 + segment.length);
        b.put((byte) 0x45).put((byte) 0).putShort((short) b.capacity());
        b.putShort((short) 0).putShort((short) 0x4000);    // id; flag DF
        b.put((byte) 64).put((byte) 6).putShort((short) 0).put(src).put(dst);
        b.putShort(10, checksum(Arrays.copyOf(b.array(), 20)));
        return b.put(segment).array();
    }

    /** Reads every field of a TCP header, as a receiver does. */
    static void decode(ByteBuffer b) {
        IO.println("source port      " + (b.getShort(0) & 0xffff));
        IO.println("destination port " + (b.getShort(2) & 0xffff));
        IO.println("sequence number  " + Integer.toUnsignedLong(b.getInt(4)));
        IO.println("ack number       " + Integer.toUnsignedLong(b.getInt(8)));
        int offset = (b.get(12) >> 4 & 0x0f) * 4;
        IO.println("data offset      " + offset / 4 + " words = " + offset
                + " bytes");
        int flags = b.get(13) & 0xff;
        List<String> names = List.of("FIN", "SYN", "RST", "PSH", "ACK", "URG", "ECE", "CWR");
        StringBuilder set = new StringBuilder();
        for (int i = 7; i >= 0; i--) {
            if ((flags & 1 << i) != 0) {
                set.append(' ').append(names.get(i));
            }
        }
        IO.println("flags            0x%02x%s".formatted(flags, set));
        IO.println("window           " + (b.getShort(14) & 0xffff));
        IO.println("checksum         0x%04x".formatted(b.getShort(16)));
        IO.println("urgent pointer   " + (b.getShort(18) & 0xffff));
        int i = 20;
        while (i < offset) {
            int kind = b.get(i) & 0xff;
            if (kind == 0) {
                IO.println("option EOL       end of the option list");
                break;
            }
            if (kind == 1) {
                IO.println("option NOP       padding");
                i++;
                continue;
            }
            int length = b.get(i + 1) & 0xff;
            String value = switch (kind) {
                case 2 -> "MSS " + (b.getShort(i + 2) & 0xffff);
                case 3 -> "window scale " + b.get(i + 2) + " (multiply by "
                        + (1 << b.get(i + 2)) + ")";
                case 4 -> "SACK permitted";
                case 8 -> "timestamps TSval "
                        + Integer.toUnsignedLong(b.getInt(i + 2))
                        + " TSecr " + Integer.toUnsignedLong(b.getInt(i + 6));
                default -> "kind " + kind;
            };
            IO.println("option kind %-4d length %-2d %s".formatted(kind, length, value));
            i += length;
        }
    }

    /** The Internet checksum (RFC 1071). */
    static short checksum(byte[] bytes) {
        long sum = 0;
        for (int i = 0; i < bytes.length; i += 2) {
            int hi = bytes[i] & 0xff;
            int lo = i + 1 < bytes.length ? bytes[i + 1] & 0xff : 0;
            sum += (hi << 8) | lo;
        }
        while ((sum >> 16) != 0) {
            sum = (sum & 0xffff) + (sum >> 16);
        }
        return (short) ~sum;
    }

    /** Writes the packets as a pcap file of raw IPv4 (link type 101). */
    static void writePcap(Path file, List<byte[]> packets) throws IOException {
        int size = 24 + packets.stream().mapToInt(p -> 16 + p.length).sum();
        ByteBuffer pcap = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        pcap.putInt(0xa1b2c3d4).putShort((short) 2).putShort((short) 4);
        pcap.putInt(0).putInt(0).putInt(65535).putInt(101);
        int micros = 0;
        for (byte[] p : packets) {
            pcap.putInt(0).putInt(micros += 150).putInt(p.length).putInt(p.length);
            pcap.put(p);
        }
        Files.write(file, pcap.array());
    }

    /** Decodes the pcap file with tcpdump (no root required for -r). */
    static String tcpdump(Path file) throws IOException {
        Process process = new ProcessBuilder("tcpdump", "-r", file.toString(), "-n")
                .redirectErrorStream(true)
                .start();
        String output = new String(process.getInputStream().readAllBytes(),
                StandardCharsets.UTF_8);
        try {
            process.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return output.stripTrailing();
    }
}
