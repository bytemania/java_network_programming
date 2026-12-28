package com.net.ch6;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** Both servers are stopped while 50 short requests and a long one are running. */
public class GracefulStop {

    static final Ed25519PrivateKeyParameters KEY = Login.newKey();

    interface Stop {
        int run() throws Exception;
    }

    /** How a stop went, and what the clients experienced. */
    record Result(String name, long stopMillis, int cut, int answered, int failed,
            boolean idleAlive, String newClient) {
        String stopLine() {
            return "%-16s stopped after %4d ms, connections cut: %d"
                    .formatted(name, stopMillis, cut);
        }

        String clientLine() {
            return "  %d answered, %d failed; idle client alive: %b; new client: %s"
                    .formatted(answered, failed, idleAlive, newClient);
        }
    }

    public static void main() throws Exception {
        run(Duration.ofSeconds(1), 3_000, 300, 150, IO::println);
        System.exit(0);
    }

    /**
     * The three stops of the book. The long request takes {@code longMillis}, the 50 short ones
     * {@code shortMillis}; the stop is called {@code beforeStop} ms after they started.
     */
    static List<Result> run(Duration limit, int longMillis, int shortMillis, int beforeStop,
            Consumer<String> log) throws Exception {
        Map<String, String> users = Map.of(Login.id(KEY), "alice");
        List<Result> results = new ArrayList<>();

        try (ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor()) {
            SyncServer sync = new SyncServer(threads, users, 10_000);
            results.add(test("blocking server", sync.address(), () -> sync.stop(limit),
                    longMillis, shortMillis, beforeStop, log));
        }
        ExecutorService workers = Executors.newFixedThreadPool(64);
        try {
            AsyncServer async = new AsyncServer(2, workers, users, 10_000);
            results.add(test("async server", async.address(), () -> async.stop(limit),
                    longMillis, shortMillis, beforeStop, log));
        } finally {
            workers.shutdownNow();
        }
        try (ExecutorService abrupt = Executors.newVirtualThreadPerTaskExecutor()) {
            SyncServer cut = new SyncServer(abrupt, users, 10_000);
            results.add(test("without waiting", cut.address(), () -> cut.stop(Duration.ZERO),
                    longMillis, shortMillis, beforeStop, log));
        }
        return results;
    }

    static Result test(String name, InetSocketAddress address, Stop stop, int longMillis,
            int shortMillis, int beforeStop, Consumer<String> log) throws Exception {
        AtomicInteger answered = new AtomicInteger(), failed = new AtomicInteger();
        SyncConnection idle = new SyncConnection(address, KEY, 10_000);
        long stopMillis;
        int cut;
        try (ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i <= 50; i++) {
                int millis = i == 0 ? longMillis : shortMillis;
                clients.execute(() -> {
                    try (var c = new SyncConnection(address, KEY, 10_000)) {
                        c.call(Frame.WAIT, Service.millis(millis));
                        answered.incrementAndGet();
                    } catch (IOException e) {
                        failed.incrementAndGet();
                    }
                });
            }
            Thread.sleep(beforeStop);
            long start = System.nanoTime();
            cut = stop.run();
            stopMillis = (System.nanoTime() - start) / 1_000_000;
        }
        String late;
        try (var c = new SyncConnection(address, KEY, 1_000)) {
            late = "served: " + c.ping(1_000);
        } catch (IOException e) {
            late = e.getClass().getSimpleName();
        }
        boolean idleAlive = idle.ping(500);
        idle.close();
        Result result = new Result(name, stopMillis, cut, answered.get(), failed.get(),
                idleAlive, late);
        log.accept(result.stopLine());
        log.accept(result.clientLine());
        return result;
    }
}
