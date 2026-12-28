package com.net.ch6;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** One blocking server with six executors, under the same load. */
public class ServerDesigns {

    static final Ed25519PrivateKeyParameters KEY = Login.newKey();
    static final Map<String, String> USERS = Map.of(Login.id(KEY), "alice");

    /** What one design did under the load. */
    record Result(String design, long millis, int served, int refused) {
        @Override
        public String toString() {
            return "%-22s %5d ms, %2d clients served, %2d refused"
                    .formatted(design, millis, served, refused);
        }
    }

    /** The two measurements of the book: the load, and the wait of a client behind idle ones. */
    record Findings(List<Result> load, Map<String, Long> waitBehindIdle) { }

    /** The six executors of the book; {@code size} is 8 in the book. */
    static Map<String, Executor> designs(int size) {
        Map<String, Executor> designs = new LinkedHashMap<>();
        designs.put("iterative", Runnable::run);
        designs.put("thread per client", r -> Thread.ofPlatform().daemon().start(r));
        designs.put("pool of %d, queue".formatted(size), Executors.newFixedThreadPool(size));
        designs.put("pool of %d, no queue".formatted(size), new ThreadPoolExecutor(size, size, 0,
                TimeUnit.SECONDS, new SynchronousQueue<>()));
        designs.put("virtual threads", Executors.newVirtualThreadPerTaskExecutor());

        Semaphore places = new Semaphore(size);
        designs.put("virtual, limit of %d".formatted(size), task -> {
            if (!places.tryAcquire()) {
                throw new RejectedExecutionException("no place free");
            }
            Thread.ofVirtual().start(() -> {
                try {
                    task.run();
                } finally {
                    places.release();
                }
            });
        });
        return designs;
    }

    public static void main() throws Exception {
        run(8, 32, 5, 10, 1_000, IO::println);
        System.exit(0);       // the pools of the designs have no daemon threads
    }

    /** Both measurements; the arguments of the book are 8, 32, 5, 10 and 1000. */
    static Findings run(int size, int clients, int requests, int millis, int idleMillis,
            Consumer<String> log) throws Exception {
        Map<String, Executor> designs = designs(size);
        log.accept("%d clients, %d requests each, %d ms per request"
                .formatted(clients, requests, millis));
        List<Result> load = new ArrayList<>();
        for (Map.Entry<String, Executor> d : designs.entrySet()) {
            Result result = load(d.getKey(), d.getValue(), clients, requests, millis);
            load.add(result);
            log.accept(result.toString());
        }

        log.accept("%d idle clients are connected; a next one waits for".formatted(size));
        Map<String, Long> waits = new LinkedHashMap<>();
        for (String name : List.of("pool of %d, queue".formatted(size), "virtual threads")) {
            long wait = waitBehindIdle(designs.get(name), size, idleMillis);
            waits.put(name, wait);
            log.accept("%-22s %5d ms".formatted(name, wait));
        }
        return new Findings(load, waits);
    }

    /** All clients start at once; each makes some calls of {@code millis} ms. */
    static Result load(String name, Executor executor, int clients, int requests, int millis)
            throws Exception {
        SyncServer server = new SyncServer(executor, USERS, 5_000);
        long start = System.nanoTime();
        int served = 0;
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < clients; i++) {
                results.add(threads.submit(() -> client(server, requests, millis)));
            }
            for (Future<Boolean> f : results) {
                served += f.get() ? 1 : 0;
            }
        }
        long elapsed = (System.nanoTime() - start) / 1_000_000;
        server.stop(Duration.ofSeconds(1));
        return new Result(name, elapsed, served, clients - served);
    }

    /** {@code size} clients connect and say nothing; how long does one more wait for its login? */
    static long waitBehindIdle(Executor executor, int size, int idleMillis) throws Exception {
        SyncServer server = new SyncServer(executor, USERS, idleMillis);
        List<SyncConnection> idle = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            idle.add(new SyncConnection(server.address(), KEY, 5_000));
        }
        long start = System.nanoTime();
        new SyncConnection(server.address(), KEY, 5_000).close();
        long wait = (System.nanoTime() - start) / 1_000_000;
        for (SyncConnection c : idle) {
            c.close();
        }
        server.stop(Duration.ofSeconds(1));
        return wait;
    }

    static boolean client(SyncServer server, int requests, int millis) {
        try (SyncConnection c = new SyncConnection(server.address(), KEY, 10_000)) {
            for (int i = 0; i < requests; i++) {
                c.call(Frame.WAIT, Service.millis(millis));
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
