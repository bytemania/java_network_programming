package com.net.ch6;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** The asynchronous pool, its queue, and the threads that run the callbacks. */
public class AsyncPoolDemo {

    static final Ed25519PrivateKeyParameters KEY = Login.newKey();

    /** What the demo found out; the strings are the ones of the output listing. */
    record Findings(long startedMillis, long answeredMillis, int opened, int openedAfterClose,
            List<String> borrowers, String order, String thenApplyThread,
            String thenApplyAsyncThread, String waitingInCallback) { }

    public static void main() throws Exception {
        run(IO::println);
        System.exit(0);
    }

    static Findings run(Consumer<String> log) throws Exception {
        ExecutorService workers = Executors.newFixedThreadPool(32);
        AsyncServer server = new AsyncServer(2, workers,
                Map.of(Login.id(KEY), "alice"), 600);
        EventLoop loop = new EventLoop("client-loop");
        AsyncPool pool = pool(loop, server, 8, 1_000);
        AsyncPool small = pool(loop, server, 1, 2);
        AsyncConnection one = null;
        try {
            long start = System.nanoTime();
            List<CompletableFuture<Frame>> calls = new ArrayList<>();
            for (int i = 0; i < 400; i++) {
                calls.add(pool.with(c -> c.call(Frame.WAIT, Service.millis(10))));
            }
            long started = (System.nanoTime() - start) / 1_000_000;
            CompletableFuture.allOf(calls.toArray(CompletableFuture[]::new)).get();
            long answered = (System.nanoTime() - start) / 1_000_000;
            int opened = pool.opened.get();
            log.accept("400 calls started after %d ms, answered after %d ms, %d connections"
                    .formatted(started, answered, opened));

            Thread.sleep(800);
            pool.with(c -> c.call(Frame.PING, new byte[0])).get();
            int openedAfterClose = pool.opened.get();
            log.accept("after the server closed them: answered, %d opened"
                    .formatted(openedAfterClose));

            CompletableFuture<AsyncConnection> first = small.acquire();
            List<CompletableFuture<AsyncConnection>> others = List.of(small.acquire(),
                    small.acquire(), small.acquire());
            others.get(0).cancel(true);          // its borrower has given up
            small.release(first.get());
            List<String> borrowers = new ArrayList<>();
            for (CompletableFuture<AsyncConnection> f : others) {
                String line = "  borrower " + (others.indexOf(f) + 2) + ": " + outcome(f);
                borrowers.add(line);
                log.accept(line);
            }

            one = AsyncConnection.open(loop, server.address(), KEY, 2_000).get();
            AsyncConnection conn = one;
            StringBuffer order = new StringBuffer();
            CompletableFuture.allOf(
                    one.call(Frame.WAIT, Service.millis(100))
                            .thenRun(() -> order.append(" slow")),
                    one.call(Frame.PING, new byte[0])
                            .thenRun(() -> order.append(" fast"))).get();
            log.accept("answers on one connection:" + order);

            String apply = one.call(Frame.WAIT, Service.millis(20))
                    .thenApply(f -> Thread.currentThread().getName()).get();
            log.accept("thenApply runs in      " + apply);
            String async = one.call(Frame.WAIT, Service.millis(20)).thenApplyAsync(
                    f -> Thread.currentThread().getName(), workers).get();
            log.accept("thenApplyAsync runs in " + async);
            String waiting = outcome(one.call(Frame.WAIT, Service.millis(20))
                    .thenApply(f -> {
                        try {                    // the loop waits for itself
                            return conn.call(Frame.PING, new byte[0])
                                    .get(500, TimeUnit.MILLISECONDS);
                        } catch (Exception e) {
                            throw new IllegalStateException(e.getClass().getSimpleName());
                        }
                    }));
            log.accept("waiting in a callback: " + waiting);
            return new Findings(started, answered, opened, openedAfterClose, borrowers,
                    order.toString(), apply, async, waiting);
        } finally {
            pool.close();
            small.close();
            if (one != null) {
                one.close();
            }
            server.stop(Duration.ofSeconds(1));
            loop.stop();
            workers.shutdownNow();
        }
    }

    static AsyncPool pool(EventLoop loop, AsyncServer server, int max, int maxWaiting)
            throws Exception {
        return new AsyncPool(loop, server.address(), KEY, new SyncPool.Settings(max,
                Duration.ofSeconds(2), Duration.ofSeconds(5), Duration.ofMinutes(1),
                Duration.ofSeconds(1), Duration.ofSeconds(1)), maxWaiting);
    }

    static String outcome(CompletableFuture<?> f) throws InterruptedException {
        try {
            f.get(3, TimeUnit.SECONDS);
            return "got a connection";
        } catch (ExecutionException e) {
            return String.valueOf(e.getCause().getMessage());
        } catch (Exception e) {
            return e.getClass().getSimpleName();
        }
    }
}
