package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.net.ProtocolException;
import java.nio.ByteBuffer;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FrameTest {

    private static final byte[] FIFTY = {0, 0, 0, 0x32};

    @Test
    void encodesTheRequestOfFigure6_1() {
        byte[] bytes = new Frame(1, Frame.WAIT, FIFTY).encode().array();
        assertThat(HexFormat.of().formatHex(bytes)).isEqualTo("00000009000000010d00000032");
    }

    @Test
    void theSmallestFrameIsNineBytesWithLengthFive() {
        ByteBuffer b = new Frame(7, Frame.PING, new byte[0]).encode();
        assertThat(b.remaining()).isEqualTo(9);
        assertThat(b.getInt(0)).isEqualTo(5);
    }

    @Test
    void decodeTakesFramesOneByOneFromABuffer() throws Exception {
        ByteBuffer in = ByteBuffer.allocate(64);
        in.put(new Frame(1, Frame.ECHO, new byte[]{1, 2, 3}).encode());
        in.put(new Frame(2, Frame.PING, new byte[0]).encode()).flip();
        Frame first = Frame.decode(in);
        Frame second = Frame.decode(in);
        assertThat(first.id()).isEqualTo(1);
        assertThat(first.payload()).containsExactly(1, 2, 3);
        assertThat(second.type()).isEqualTo(Frame.PING);
        assertThat(in.hasRemaining()).isFalse();
        assertThat(Frame.decode(in)).isNull();
    }

    @Test
    void decodeReturnsNullAndLeavesTheBufferUntouchedUntilTheFrameIsComplete() throws Exception {
        ByteBuffer whole = new Frame(3, Frame.ECHO, new byte[]{9, 9}).encode();
        for (int cut = 0; cut < whole.remaining(); cut++) {
            ByteBuffer part = whole.duplicate().limit(cut);
            assertThat(Frame.decode(part)).isNull();
            assertThat(part.position()).isZero();
        }
        assertThat(Frame.decode(whole.duplicate())).isNotNull();
    }

    @Test
    void readWaitsForOneFrameAndEndsWithNullAtTheEndOfTheStream() throws Exception {
        byte[] bytes = new Frame(5, Frame.ECHO, new byte[]{4}).encode().array();
        var in = new ByteArrayInputStream(bytes);
        Frame f = Frame.read(in);
        assertThat(f.id()).isEqualTo(5);
        assertThat(f.type()).isEqualTo(Frame.ECHO);
        assertThat(f.payload()).containsExactly(4);
        assertThat(Frame.read(in)).isNull();
    }

    @Test
    void aStreamThatEndsInTheMiddleIsAnError() {
        byte[] bytes = new Frame(5, Frame.ECHO, new byte[]{4, 5}).encode().array();
        for (int cut : new int[]{2, 4, 8, bytes.length - 1}) {
            byte[] part = java.util.Arrays.copyOf(bytes, cut);
            assertThatThrownBy(() -> Frame.read(new ByteArrayInputStream(part)))
                    .isInstanceOf(EOFException.class).hasMessage("half a frame");
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 4, 5 + Frame.MAX_PAYLOAD + 1, Integer.MAX_VALUE})
    void badLengthsAreRefusedBeforeAnyAllocation(int length) {
        byte[] head = ByteBuffer.allocate(4).putInt(length).array();
        assertThatThrownBy(() -> Frame.read(new ByteArrayInputStream(head)))
                .isInstanceOf(ProtocolException.class);
        assertThatThrownBy(() -> Frame.decode(ByteBuffer.wrap(head)))
                .isInstanceOf(ProtocolException.class);
    }

    @Test
    void thePayloadLimitIsAccepted() throws Exception {
        Frame big = new Frame(1, Frame.ECHO, new byte[Frame.MAX_PAYLOAD]);
        ByteBuffer b = big.encode();
        assertThat(b.remaining()).isEqualTo(Frame.MAX_SIZE);
        assertThat(Frame.decode(b).payload()).hasSize(Frame.MAX_PAYLOAD);
    }

    @Test
    void negativeAndLargeRequestNumbersSurvive() throws Exception {
        Frame f = Frame.decode(new Frame(Integer.MIN_VALUE, Frame.OK, new byte[0]).encode());
        assertThat(f.id()).isEqualTo(Integer.MIN_VALUE);
    }
}
