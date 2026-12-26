package com.net.ch5;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** One response of 16 MiB on a non-blocking channel, written in four ways. */
public class PartialWrites {

    static final int SIZE = 16 << 20;
    static final long IDLE_MILLIS = 1_000;

    /** How many writes were made, and how many of them (or wakeups) did nothing. */
    record Counts(long calls, long useless) { }

    /** What one variant achieved: the bytes that reached the reader, and its counts. */
    record Result(String name, long arrived, long writes, long useless) { }

    interface Writer {
        Counts write(SocketChannel ch, ByteBuffer data) throws IOException;
    }

    static void main() throws Exception {
        runAll(SIZE, IDLE_MILLIS, IO::println);
    }

    static List<Result> runAll(int size, long idleMillis, Consumer<String> log) throws Exception {
        List<Result> results = new ArrayList<>();
        results.add(run("write once", PartialWrites::once, size, log));
        results.add(run("loop until done", PartialWrites::spin, size, log));
        results.add(run("OP_WRITE while needed",
                (ch, data) -> withSelector(ch, data, false, idleMillis), size, log));
        results.add(run("OP_WRITE for ever",
                (ch, data) -> withSelector(ch, data, true, idleMillis), size, log));
        return results;
    }

    static Counts once(SocketChannel ch, ByteBuffer data) throws IOException {
        ch.write(data);                          // the return value is ignored
        return new Counts(1, 0);
    }

    static Counts spin(SocketChannel ch, ByteBuffer data) throws IOException {
        long calls = 0;
        long zeros = 0;
        while (data.hasRemaining()) {
            calls++;
            if (ch.write(data) == 0) {
                zeros++;                         // burns the processor
            }
        }
        return new Counts(calls, zeros);
    }

    /** Waits for room, then stays idle on the connection for a while longer. */
    static Counts withSelector(SocketChannel ch, ByteBuffer data, boolean forever,
            long idleMillis) throws IOException {
        long calls = 0;
        long idle = 0;
        try (Selector selector = Selector.open()) {
            SelectionKey key = ch.register(selector, SelectionKey.OP_WRITE);
            long end = 0;
            while (true) {
                long left = end == 0 ? 0 : end - System.nanoTime();
                if (end != 0 && left <= 0) {
                    return new Counts(calls, idle);
                }
                selector.select(TimeUnit.NANOSECONDS.toMillis(left) + 1);
                selector.selectedKeys().clear();
                if (data.hasRemaining()) {
                    calls++;
                    ch.write(data);
                } else {
                    idle++;                      // woken with nothing to do
                }
                if (!data.hasRemaining() && end == 0) {
                    end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(idleMillis);
                    if (!forever) {
                        key.interestOps(SelectionKey.OP_READ);
                    }
                }
            }
        }
    }

    static Result run(String name, Writer writer, int size, Consumer<String> log)
            throws Exception {
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
                SocketChannel client = SocketChannel.open(listener.getLocalAddress());
                SocketChannel server = listener.accept()) {
            long[] received = new long[1];
            Thread reader = Thread.ofPlatform().start(() ->
                    received[0] = slowRead(client));
            server.configureBlocking(false);
            Counts r = writer.write(server, ByteBuffer.allocateDirect(size));
            server.shutdownOutput();
            reader.join();
            log.accept("%-21s %,10d bytes arrived; %,7d writes, %,9d useless"
                    .formatted(name, received[0], r.calls(), r.useless()));
            return new Result(name, received[0], r.calls(), r.useless());
        }
    }

    /** Reads about 64 KiB every millisecond. */
    static long slowRead(SocketChannel ch) {
        ByteBuffer buf = ByteBuffer.allocateDirect(64 << 10);
        long total = 0;
        try {
            int n;
            while ((n = ch.read(buf.clear())) >= 0) {
                total += n;
                Thread.sleep(1);
            }
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
        return total;
    }
}
