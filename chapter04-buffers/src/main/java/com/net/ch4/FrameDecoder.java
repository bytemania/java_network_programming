package com.net.ch4;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ProtocolException;
import java.nio.ByteBuffer;
import java.nio.channels.ReadableByteChannel;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.Random;
import java.util.function.Consumer;

/** Length-prefixed frames decoded from a ByteBuffer, whatever the reads return. */
public class FrameDecoder {

    static final int CAPACITY = 8 * 1024;
    static final int MAX_FRAME = CAPACITY - 4;            // a whole frame must fit
    static final int FRAMES = 2_000;

    /** What the receiver counted. */
    record Stats(int frames, int reads, int split) {
        @Override
        public String toString() {
            return "%d frames in %d reads; %d reads ended inside a frame;"
                    .formatted(frames, reads, split) + " every frame checked";
        }
    }

    static void main() throws Exception {
        IO.println(roundTrip(FRAMES));
    }

    /** Sends the frames over a loopback channel in random pieces and decodes them. */
    static Stats roundTrip(int frames) throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(loopback, 0));
                SocketChannel out = SocketChannel.open(listener.getLocalAddress());
                SocketChannel in = listener.accept()) {
            Thread.ofVirtual().start(() -> send(out, frames));
            return receive(in, frames);
        }
    }

    /** Reads until the end of the stream and checks every frame against the sender's. */
    static Stats receive(ReadableByteChannel in, int expectedFrames) throws IOException {
        ByteBuffer buf = ByteBuffer.allocate(CAPACITY);       // write mode
        Random sizes = new Random(42);                        // same as the sender
        int[] frames = {0};
        int reads = 0, split = 0;
        while (in.read(buf) >= 0) {
            reads++;
            buf.flip();                                       // read mode
            extract(buf, payload -> {
                check(payload, frames[0], sizes.nextInt(MAX_FRAME + 1));
                frames[0]++;
            });
            if (buf.hasRemaining()) {
                split++;                                      // a frame continues
            }
            buf.compact();                                    // back to write mode
        }
        if (frames[0] != expectedFrames) {
            throw new IllegalStateException("expected " + expectedFrames + " frames, got "
                    + frames[0]);
        }
        return new Stats(frames[0], reads, split);
    }

    /**
     * Hands every complete frame of a buffer in read mode to the sink, and leaves the
     * position at the start of the first incomplete one.
     *
     * @return the number of frames handed over
     */
    static int extract(ByteBuffer buf, Consumer<ByteBuffer> sink) throws ProtocolException {
        int count = 0;
        while (buf.remaining() >= 4) {
            int length = buf.getInt(buf.position());          // peek, do not move
            if (length < 0 || length > MAX_FRAME) {
                throw new ProtocolException("frame length " + length);
            }
            if (buf.remaining() < 4 + length) {
                break;                                        // wait for the rest
            }
            buf.position(buf.position() + 4);
            ByteBuffer payload = buf.slice(buf.position(), length);
            buf.position(buf.position() + length);
            sink.accept(payload);
            count++;
        }
        return count;
    }

    static void check(ByteBuffer payload, int index, int expectedLength) {
        if (payload.remaining() != expectedLength) {
            throw new IllegalStateException("frame " + index + ": wrong length");
        }
        while (payload.hasRemaining()) {
            if (payload.get() != (byte) index) {
                throw new IllegalStateException("frame " + index + ": wrong byte");
            }
        }
    }

    /** Writes the frames as one stream, in pieces of random size. */
    static void send(SocketChannel out, int frames) {
        Random sizes = new Random(42), pieces = new Random(7);
        ByteBuffer stream = ByteBuffer.allocate(frames * (MAX_FRAME + 4));
        for (int i = 0; i < frames; i++) {
            int length = sizes.nextInt(MAX_FRAME + 1);
            stream.putInt(length);
            for (int j = 0; j < length; j++) {
                stream.put((byte) i);
            }
        }
        stream.flip();
        try (out) {
            while (stream.hasRemaining()) {
                int n = Math.min(stream.remaining(), 1 + pieces.nextInt(3_000));
                ByteBuffer piece = stream.slice(stream.position(), n);
                while (piece.hasRemaining()) {
                    out.write(piece);
                }
                stream.position(stream.position() + n);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
