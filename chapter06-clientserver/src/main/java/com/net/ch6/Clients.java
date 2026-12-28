package com.net.ch6;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** Four ways to send the same calls, never more than 64 at the same time. */
public class Clients {

    static final Ed25519PrivateKeyParameters KEY = Login.newKey();
    static final int IN_PROGRESS = 64;

    /** The time of 4000 quick calls and of 1000 slow ones, and the connections that were used. */
    record Row(String way, long fastMillis, long slowMillis, int connections) {
        @Override
        public String toString() {
            return "%-22s %11d ms %11d ms %12s".formatted(way, fastMillis, slowMillis,
                    connections);
        }
    }

    public static void main() throws Exception {
        run(4_000, 1_000, 10, IO::println);
        System.exit(0);
    }

    /**
     * The table of the book: {@code fast} calls of 0 ms and {@code slow} calls of
     * {@code slowMillis} ms, in each of the four ways; the first round only warms up.
     */
    static List<Row> run(int fast, int slow, int slowMillis, Consumer<String> log)
            throws Exception {
        ExecutorService workers = Executors.newFixedThreadPool(IN_PROGRESS);
        AsyncServer server = new AsyncServer(2, workers,
                Map.of(Login.id(KEY), "alice"), 30_000);
        ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
        EventLoop loop = new EventLoop("client-loop");
        SyncPool.Settings eight = SyncPool.Settings.of(8);
        SyncPool sync = new SyncPool(server.address(), KEY, eight);
        AsyncPool async = new AsyncPool(loop, server.address(), KEY, eight, IN_PROGRESS);
        AsyncConnection one = AsyncConnection.open(loop, server.address(), KEY, 5_000)
                .get();
        try {
            Map<String, Function<byte[], CompletableFuture<Frame>>> ways = Map.of(
                    "1 new connection", wait -> blocking(threads, () -> {
                        try (var c = new SyncConnection(server.address(), KEY, 5_000)) {
                            return c.call(Frame.WAIT, wait);
                        }
                    }),
                    "2 blocking pool of 8", wait -> blocking(threads, () -> {
                        try (SyncPool.Lease c = sync.borrow()) {
                            return c.call(Frame.WAIT, wait);
                        }
                    }),
                    "3 async pool of 8", wait -> async.with(
                            c -> c.call(Frame.WAIT, wait)),
                    "4 one connection", wait -> one.call(Frame.WAIT, wait));

            log.accept("%-22s %14s %14s %12s".formatted("", fast + " x 0 ms",
                    slow + " x " + slowMillis + " ms", "connections"));
            List<Row> rows = new ArrayList<>();
            for (int round = 0; round < 2; round++) {
                for (String way : ways.keySet().stream().sorted().toList()) {
                    int before = server.accepted.get();
                    long fastTime = time(fast, () -> ways.get(way).apply(Service.millis(0)));
                    long slowTime = time(slow,
                            () -> ways.get(way).apply(Service.millis(slowMillis)));
                    if (round == 1) {            // the first round warms up
                        int connections = way.startsWith("1") ? server.accepted.get() - before
                                : way.startsWith("2") ? sync.opened.get()
                                : way.startsWith("3") ? async.opened.get() : 1;
                        rows.add(new Row(way, fastTime, slowTime, connections));
                        log.accept(rows.getLast().toString());
                    }
                }
            }
            return rows;
        } finally {
            sync.close();
            async.close();
            one.close();
            server.stop(Duration.ofSeconds(1));
            loop.stop();
            threads.shutdownNow();
            workers.shutdownNow();
        }
    }

    interface Call {
        Frame run() throws Exception;
    }

    static CompletableFuture<Frame> blocking(ExecutorService threads, Call call) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return call.run();
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, threads);
    }

    static long time(int calls, Supplier<CompletableFuture<Frame>> way)
            throws InterruptedException {
        Semaphore running = new Semaphore(IN_PROGRESS);
        AtomicInteger failed = new AtomicInteger();
        long start = System.nanoTime();
        for (int i = 0; i < calls; i++) {
            running.acquire();
            way.get().whenComplete((f, e) -> {
                if (e != null || f.type() != Frame.OK) {
                    failed.incrementAndGet();
                }
                running.release();
            });
        }
        running.acquire(IN_PROGRESS);
        if (failed.get() > 0) {
            throw new IllegalStateException(failed + " calls failed");
        }
        return (System.nanoTime() - start) / 1_000_000;
    }
}
