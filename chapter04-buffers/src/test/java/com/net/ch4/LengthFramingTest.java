package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.OutputStream;
import java.net.ProtocolException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;

class LengthFramingTest {

    private static byte[] hex(String s) {
        return HexFormat.of().parseHex(s);
    }

    @Test
    void framesTravelThroughASocketAndTheStreamEndsCleanly() throws Exception {
        List<String> log = new ArrayList<>();

        List<Integer> sizes = LengthFraming.sendFrames(new int[] {5, 0, 70_000}, log::add);

        assertThat(sizes).containsExactly(5, 0, 70_000);
        assertThat(log).containsExactly("frame of 5 bytes", "frame of 0 bytes",
                "frame of 70000 bytes", "end of stream between frames: clean close");
    }

    @Test
    void aFrameIsAFourByteBigEndianLengthAndThePayloadInOneWrite() throws Exception {
        List<Integer> calls = new ArrayList<>();
        ByteArrayOutputStream sink = new ByteArrayOutputStream();
        OutputStream counting = new OutputStream() {
            @Override
            public void write(int b) {
                calls.add(1);
                sink.write(b);
            }

            @Override
            public void write(byte[] b, int off, int len) {
                calls.add(len);
                sink.write(b, off, len);
            }
        };

        LengthFraming.writeFrame(counting, new byte[] {'h', 'i'});

        assertThat(calls).containsExactly(6);
        assertThat(sink.toByteArray()).containsExactly(0, 0, 0, 2, 'h', 'i');
    }

    @Test
    void writeFrameRefusesAPayloadOverTheMaximum() {
        assertThatThrownBy(() -> LengthFraming.writeFrame(OutputStream.nullOutputStream(),
                new byte[LengthFraming.MAX_FRAME + 1]))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aFrameOfExactlyTheMaximumIsAccepted() throws Exception {
        ByteArrayOutputStream sink = new ByteArrayOutputStream();
        LengthFraming.writeFrame(sink, new byte[LengthFraming.MAX_FRAME]);

        byte[] back = LengthFraming.readFrame(new ByteArrayInputStream(sink.toByteArray()));

        assertThat(back).hasSize(LengthFraming.MAX_FRAME);
    }

    @Test
    void checkedDecoderNamesEveryHostileInput() {
        assertThat(LengthFraming.checked(hex("ffffffff")))
                .isEqualTo("java.net.ProtocolException: frame length -1 outside 0..1048576");
        assertThat(LengthFraming.checked(hex("7fffffff")))
                .isEqualTo("java.net.ProtocolException: frame length 2147483647 outside 0..1048576");
        assertThat(LengthFraming.checked(hex("40000000")))
                .isEqualTo("java.net.ProtocolException: frame length 1073741824 outside 0..1048576");
        assertThat(LengthFraming.checked(hex("00100001")))
                .isEqualTo("java.net.ProtocolException: frame length 1048577 outside 0..1048576");
        assertThat(LengthFraming.checked(hex("00000064" + "00".repeat(40))))
                .isEqualTo("java.io.EOFException: truncated frame: 40 of 100 bytes");
    }

    @Test
    void naiveDecoderFailsOnEveryHostileInput() {
        assertThat(LengthFraming.naive(hex("ffffffff")))
                .isEqualTo("java.lang.NegativeArraySizeException: -1");
        assertThat(LengthFraming.naive(hex("7fffffff"))).startsWith("java.lang.OutOfMemoryError");
        assertThat(LengthFraming.naive(hex("40000000"))).startsWith("java.lang.OutOfMemoryError");
        assertThat(LengthFraming.naive(hex("00100001"))).isEqualTo("java.io.EOFException");
        assertThat(LengthFraming.naive(hex("00000064" + "00".repeat(40))))
                .isEqualTo("java.io.EOFException");
    }

    @Test
    void attackPrintsTheBooksFiveBlocks() {
        List<String> log = new ArrayList<>();

        LengthFraming.attack(log::add);

        assertThat(log).hasSize(5 * 4);
        assertThat(log).contains("ffffffff", "7fffffff", "40000000", "00100001",
                "00000064 + 40 bytes");
    }

    @Test
    void truncatedHeaderAndCleanEndAreTold() throws Exception {
        assertThat(LengthFraming.readFrame(new ByteArrayInputStream(new byte[0]))).isNull();
        assertThatThrownBy(() -> LengthFraming.readFrame(
                new ByteArrayInputStream(new byte[] {0, 0})))
                .isInstanceOf(EOFException.class)
                .hasMessage("end of stream inside a header");
    }

    @Test
    void theLimitIsCheckedBeforeAnythingIsAllocated() {
        // a 1 GiB announcement on a 256 MiB test heap must be refused, not attempted
        assertThatThrownBy(() -> LengthFraming.readFrame(
                new ByteArrayInputStream(hex("40000000"))))
                .isInstanceOf(ProtocolException.class);
        assertThat(Runtime.getRuntime().maxMemory()).isLessThan(1L << 30);
    }

    @Test
    void anEmptyPayloadIsAValidFrame() throws Exception {
        assertThat(LengthFraming.readFrame(new ByteArrayInputStream(hex("00000000"))))
                .isEmpty();
    }
}
