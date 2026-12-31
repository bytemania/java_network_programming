package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.ProtocolException;
import java.nio.ByteBuffer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FramesTest {

    @Test
    void readsOneFrameAfterTheOther() throws IOException {
        byte[] first = Frames.wrap(new byte[] {1, 2, 3});
        byte[] empty = Frames.wrap(new byte[0]);
        DataInputStream in = stream(HybridExchange.join(first, empty));

        assertThat(first).containsExactly(0, 0, 0, 3, 1, 2, 3);
        assertThat(Frames.read(in)).isEqualTo(first);
        assertThat(Frames.read(in)).isEqualTo(empty);
        assertThatThrownBy(() -> Frames.read(in)).isInstanceOf(EOFException.class);
    }

    @Test
    void acceptsTheLongestFrame() throws IOException {
        byte[] longest = Frames.wrap(new byte[FrameCipher.MAX]);

        assertThat(Frames.read(stream(longest))).isEqualTo(longest);
    }

    /** Only the four bytes of the length are there: it is refused before a body is read. */
    @ParameterizedTest
    @ValueSource(ints = {-1, FrameCipher.MAX + 1, Integer.MAX_VALUE})
    void refusesAnImpossibleLengthAtOnce(int length) {
        byte[] head = ByteBuffer.allocate(4).putInt(length).array();

        assertThatThrownBy(() -> Frames.read(stream(head)))
                .isInstanceOf(ProtocolException.class)
                .hasMessage("a frame of " + length + " bytes");
    }

    @Test
    void aCutOffFrameIsNotReturned() {
        byte[] half = {0, 0, 0, 3, 1};

        assertThatThrownBy(() -> Frames.read(stream(half))).isInstanceOf(EOFException.class);
    }

    private static DataInputStream stream(byte[] bytes) {
        return new DataInputStream(new ByteArrayInputStream(bytes));
    }
}
