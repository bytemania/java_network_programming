package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.ProtocolException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FrameDecoderTest {

    private static ByteBuffer frame(byte... payload) {
        return ByteBuffer.allocate(4 + payload.length).putInt(payload.length).put(payload)
                .flip();
    }

    private static byte[] copy(ByteBuffer b) {
        byte[] bytes = new byte[b.remaining()];
        b.get(bytes);
        return bytes;
    }

    @Test
    void completeFramesAreHandedOverAndTheRestStaysInTheBuffer() throws Exception {
        ByteBuffer buf = ByteBuffer.allocate(64);
        buf.put(frame((byte) 1, (byte) 2)).put(frame()).put(frame((byte) 9)); // 3 frames
        buf.put(new byte[] {0, 0, 0, 5, 7, 7});                               // 2 of 5 bytes
        buf.flip();
        List<byte[]> got = new ArrayList<>();

        int count = FrameDecoder.extract(buf, p -> got.add(copy(p)));

        assertThat(count).isEqualTo(3);
        assertThat(got).containsExactly(new byte[] {1, 2}, new byte[0], new byte[] {9});
        assertThat(buf.remaining()).isEqualTo(6);             // the incomplete frame waits
        assertThat(buf.getInt(buf.position())).isEqualTo(5);
    }

    @Test
    void aFrameFedOneByteAtATimeIsDecodedExactlyOnce() throws Exception {
        byte[] whole = copy(frame((byte) 4, (byte) 5, (byte) 6));
        ByteBuffer buf = ByteBuffer.allocate(FrameDecoder.CAPACITY);
        List<byte[]> got = new ArrayList<>();
        int calls = 0;

        for (byte b : whole) {
            buf.put(b);                                       // write mode
            buf.flip();
            calls += FrameDecoder.extract(buf, p -> got.add(copy(p)));
            buf.compact();
        }

        assertThat(calls).isEqualTo(1);
        assertThat(got).containsExactly(new byte[] {4, 5, 6});
        assertThat(buf.position()).isZero();                  // nothing left over
    }

    @Test
    void fewerThanFourBytesIsNotEvenALength() throws Exception {
        ByteBuffer buf = ByteBuffer.wrap(new byte[] {0, 0, 0});

        assertThat(FrameDecoder.extract(buf, p -> { })).isZero();
        assertThat(buf.remaining()).isEqualTo(3);
    }

    @Test
    void aLengthBeyondTheMaximumOrNegativeIsAProtocolError() {
        ByteBuffer tooBig = ByteBuffer.allocate(4).putInt(FrameDecoder.MAX_FRAME + 1).flip();
        ByteBuffer negative = ByteBuffer.allocate(4).putInt(-1).flip();

        assertThatThrownBy(() -> FrameDecoder.extract(tooBig, p -> { }))
                .isInstanceOf(ProtocolException.class)
                .hasMessage("frame length " + (FrameDecoder.MAX_FRAME + 1));
        assertThatThrownBy(() -> FrameDecoder.extract(negative, p -> { }))
                .isInstanceOf(ProtocolException.class).hasMessage("frame length -1");
    }

    @Test
    void aFrameOfExactlyTheMaximumFitsInTheBuffer() throws Exception {
        ByteBuffer buf = ByteBuffer.allocate(FrameDecoder.CAPACITY);
        buf.putInt(FrameDecoder.MAX_FRAME).put(new byte[FrameDecoder.MAX_FRAME]).flip();

        int count = FrameDecoder.extract(buf, p -> assertThat(p.remaining())
                .isEqualTo(FrameDecoder.MAX_FRAME));

        assertThat(count).isEqualTo(1);
        assertThat(buf.remaining()).isZero();
    }

    @Test
    void aSliceSharesMemoryWithTheBufferSoItMustBeCopiedBeforeCompact() throws Exception {
        ByteBuffer buf = ByteBuffer.allocate(32);
        buf.put(frame((byte) 1, (byte) 2, (byte) 3)).flip();
        ByteBuffer[] slice = new ByteBuffer[1];
        byte[][] copied = new byte[1][];

        FrameDecoder.extract(buf, p -> {
            slice[0] = p;
            copied[0] = copy(p.duplicate());                  // a copy taken in time
        });
        buf.clear();
        buf.put(new byte[] {9, 9, 9, 9, 9, 9, 9});            // the next read overwrites it

        assertThat(copied[0]).containsExactly(1, 2, 3);       // the copy is safe
        assertThat(copy(slice[0])).containsExactly(9, 9, 9);  // the slice saw the new bytes
    }

    @Test
    void checkAcceptsTheSendersPatternAndRejectsADifferentOne() {
        ByteBuffer ok = ByteBuffer.wrap(new byte[] {7, 7, 7});

        FrameDecoder.check(ok, 7, 3);

        assertThatThrownBy(() -> FrameDecoder.check(ByteBuffer.wrap(new byte[] {7, 8}), 7, 2))
                .hasMessage("frame 7: wrong byte");
        assertThatThrownBy(() -> FrameDecoder.check(ByteBuffer.wrap(new byte[] {7}), 7, 2))
                .hasMessage("frame 7: wrong length");
    }

    @Test
    void manyFramesInRandomPiecesAreAllDecodedThroughASocket() throws Exception {
        FrameDecoder.Stats stats = FrameDecoder.roundTrip(300);

        assertThat(stats.frames()).isEqualTo(300);
        assertThat(stats.reads()).isGreaterThan(1);
        assertThat(stats.split()).isBetween(1, stats.reads());   // reads end inside frames
    }

    @Test
    void statsFormatLikeTheBook() {
        assertThat(new FrameDecoder.Stats(2000, 1445, 1444).toString()).isEqualTo(
                "2000 frames in 1445 reads; 1444 reads ended inside a frame; every frame checked");
    }
}
