package com.net.ch5;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Header and body in separate buffers, written and read with one call. */
public class ScatterGather {

    static final int FRAMES = 200_000;
    static final int BODY = 1024;

    interface Sender {
        void send(SocketChannel ch, ByteBuffer header, ByteBuffer body)
                throws IOException;
    }

    /** The example of the figure: one gathering write, one scattering read, 3000 buffers. */
    record Demo(long gathered, long scattered, int header, String body, long manyWritten) { }

    /** How long one way of sending took, and how many bytes the reader received. */
    record Timing(String name, int frames, long millis, long received) { }

    /** A gathering write that stopped in the middle, and where each buffer stands. */
    record Partial(long written, int headerPosition, int bodyPosition, int bodyRemaining) { }

    static void main() throws Exception {
        demo(IO::println);
        timings(FRAMES, IO::println);
    }

    static Demo demo(Consumer<String> log) throws Exception {
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
                SocketChannel out = SocketChannel.open(listener.getLocalAddress());
                SocketChannel in = listener.accept()) {
            ByteBuffer[] parts = {ByteBuffer.allocateDirect(4).putInt(5).flip(),
                    ByteBuffer.allocateDirect(5).put("hello".getBytes()).flip()};
            long gathered = out.write(parts);
            log.accept("gathering write: " + gathered + " bytes");

            ByteBuffer header = ByteBuffer.allocate(4);
            ByteBuffer body = ByteBuffer.allocate(8);
            long scattered = in.read(new ByteBuffer[] {header, body});
            int length = header.flip().getInt();
            String text = new String(body.array(), 0, body.position());
            log.accept("scattering read: " + scattered + " bytes, header "
                    + length + ", body " + text);

            ByteBuffer[] many = new ByteBuffer[3_000];
            Arrays.setAll(many, _ -> ByteBuffer.allocateDirect(1));
            long manyWritten = out.write(many);
            log.accept("3000 one-byte buffers: one call wrote " + manyWritten);
            return new Demo(gathered, scattered, length, text, manyWritten);
        }
    }

    /**
     * Writes a 4-byte header and a body that is larger than the send buffer on a
     * non-blocking channel, so that the call stops inside the body.
     */
    static Partial partial(int bodySize) throws Exception {
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
                SocketChannel out = SocketChannel.open(listener.getLocalAddress());
                SocketChannel in = listener.accept()) {
            out.configureBlocking(false);
            ByteBuffer header = ByteBuffer.allocateDirect(4).putInt(bodySize).flip();
            ByteBuffer body = ByteBuffer.allocateDirect(bodySize);
            long written = out.write(new ByteBuffer[] {header, body});
            // the peer is open but nobody reads: in is only here to keep the connection alive
            if (!in.isOpen()) {
                throw new IllegalStateException("peer closed");
            }
            return new Partial(written, header.position(), body.position(), body.remaining());
        }
    }

    static List<Timing> timings(int frames, Consumer<String> log) throws Exception {
        List<Timing> results = new ArrayList<>();
        ByteBuffer joined = ByteBuffer.allocateDirect(4 + BODY);
        for (int round = 0; round < 2; round++) {            // the first warms up
            List<Timing> t = new ArrayList<>();
            t.add(time("two writes", frames, (ch, header, body) -> {
                writeFully(ch, header);
                writeFully(ch, body);
            }));
            t.add(time("copy, one write", frames, (ch, header, body) -> writeFully(ch,
                    joined.clear().put(header).put(body).flip())));
            t.add(time("gathering write", frames, (ch, header, body) -> {
                ByteBuffer[] both = {header, body};
                while (body.hasRemaining()) {                // the last buffer
                    ch.write(both);
                }
            }));
            if (round > 0) {
                for (Timing x : t) {
                    log.accept("%-16s %,d frames of 4 + %d bytes: %4d ms".formatted(
                            x.name(), x.frames(), BODY, x.millis()));
                }
                results.addAll(t);
            }
        }
        return results;
    }

    static void writeFully(SocketChannel ch, ByteBuffer b) throws IOException {
        while (b.hasRemaining()) {
            ch.write(b);
        }
    }

    static Timing time(String name, int frames, Sender sender) throws Exception {
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
                SocketChannel out = SocketChannel.open(listener.getLocalAddress());
                SocketChannel in = listener.accept()) {
            out.setOption(StandardSocketOptions.TCP_NODELAY, true);
            long[] received = new long[1];
            Thread reader = Thread.ofPlatform().start(() -> received[0] = discard(in));
            ByteBuffer header = ByteBuffer.allocateDirect(4).putInt(BODY).flip();
            ByteBuffer body = ByteBuffer.allocateDirect(BODY);
            long start = System.nanoTime();
            for (int i = 0; i < frames; i++) {
                sender.send(out, header.rewind(), body.rewind());
            }
            out.shutdownOutput();
            reader.join();
            return new Timing(name, frames, (System.nanoTime() - start) / 1_000_000,
                    received[0]);
        }
    }

    static long discard(SocketChannel in) {
        ByteBuffer buf = ByteBuffer.allocateDirect(64 * 1024);
        long total = 0;
        try {
            int n;
            while ((n = in.read(buf.clear())) >= 0) {
                total += n;
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return total;
    }
}
