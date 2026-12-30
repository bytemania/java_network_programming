package com.net.ch6;

import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** What pooling buffers saves, and the two mistakes it makes possible. */
public class BufferPoolDemo {

    static final int SIZE = 64 * 1024, TIMES = 100_000;
    static ByteBuffer last;                      // keeps the allocation alive

    /** The cost of getting one buffer, and what the direct pool of the JVM holds after it. */
    record Timing(String name, long nanos, long directCount, long directMiB) {
        @Override
        public String toString() {
            return "%-16s %6d ns each; direct buffers now: %5d, %4d MiB"
                    .formatted(name, nanos, directCount, directMiB);
        }
    }

    /** The buffers of the first loop of the server after the clients have logged in. */
    record Idle(int connections, int lent, int allocated) {
        @Override
        public String toString() {
            return "%d connections, all idle: %d buffers lent, %d ever allocated"
                    .formatted(connections, lent, allocated);
        }
    }

    record Findings(List<Timing> timings, String stillReadable, String givenTwice, Idle idle) { }

    public static void main() throws Exception {
        run(TIMES, 1_000, IO::println);
        System.exit(0);
    }

    static Findings run(int times, int connections, Consumer<String> log) throws Exception {
        BufferPool pool = new BufferPool(SIZE, 16);
        List<Timing> timings = new ArrayList<>();
        for (int round = 0; round < 2; round++) {
            time(round, "allocate (heap)", () -> ByteBuffer.allocate(SIZE), null, times, timings);
            time(round, "allocateDirect", () -> ByteBuffer.allocateDirect(SIZE), null, times,
                    timings);
            time(round, "pool", pool::take, pool, times, timings);
        }
        timings.forEach(t -> log.accept(t.toString()));

        ByteBuffer b = pool.take();
        b.put("password=secret".getBytes(StandardCharsets.UTF_8));
        pool.give(b);
        ByteBuffer next = pool.take();
        byte[] old = new byte[15];
        next.get(0, old);
        String readable = new String(old, StandardCharsets.UTF_8);
        log.accept("the next borrower can read: " + readable);
        pool.give(next);
        String twice = null;
        try {
            pool.give(next);
        } catch (IllegalStateException e) {
            twice = e.getMessage();
            log.accept("given back twice: " + twice);
        }
        Idle idle = idle(connections);
        log.accept(idle.toString());
        return new Findings(timings, readable, twice, idle);
    }

    /** Logs in {@code connections} clients on a server with one loop, and leaves them idle. */
    static Idle idle(int connections) throws Exception {
        Ed25519PrivateKeyParameters key = Login.newKey();
        ExecutorService workers = Executors.newFixedThreadPool(4);
        AsyncServer server = new AsyncServer(1, workers, Map.of(Login.id(key), "alice"),
                30_000);
        EventLoop loop = new EventLoop("client-loop");
        List<CompletableFuture<AsyncConnection>> clients = new ArrayList<>();
        try {
            for (int i = 0; i < connections; i++) {
                clients.add(AsyncConnection.open(loop, server.address(), key, 20_000));
            }
            CompletableFuture.allOf(clients.toArray(CompletableFuture[]::new)).get();
            BufferPool used = server.loops[0].buffers;
            // ask on the loop's own thread: it sends an answer before it gives the buffer
            // back, so another thread could still count the last one as lent
            return CompletableFuture.supplyAsync(
                    () -> new Idle(connections, used.lent(), used.total()),
                    server.loops[0]::execute).get();
        } finally {
            for (CompletableFuture<AsyncConnection> c : clients) {
                if (c.isDone() && !c.isCompletedExceptionally()) {
                    c.join().close();
                }
            }
            server.stop(Duration.ofSeconds(2));
            loop.stop();
            workers.shutdownNow();
        }
    }

    /** Only the second round is reported: the first one warms up. */
    static void time(int round, String name, Supplier<ByteBuffer> source, BufferPool pool,
            int times, List<Timing> timings) {
        long start = System.nanoTime();
        for (int i = 0; i < times; i++) {
            last = source.get();
            last.put(0, (byte) i);
            if (pool != null) {
                pool.give(last);
            }
        }
        long nanos = (System.nanoTime() - start) / times;
        if (round == 1) {
            BufferPoolMXBean direct = ManagementFactory.getPlatformMXBeans(
                    BufferPoolMXBean.class).stream()
                    .filter(p -> p.getName().equals("direct")).findFirst().orElseThrow();
            timings.add(new Timing(name, nanos, direct.getCount(),
                    direct.getTotalCapacity() >> 20));
        }
    }
}
