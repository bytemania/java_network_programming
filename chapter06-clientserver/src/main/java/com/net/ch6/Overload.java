package com.net.ch6;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** More requests than four workers can handle, with and without a queue limit. */
public class Overload {

    static final Ed25519PrivateKeyParameters KEY = Login.newKey();

    /** What one load did: answers, refusals, and the time from the planned start of a request. */
    record Row(String queue, int rate, int answered, int busy, long medianMillis, long p99Millis) {
        @Override
        public String toString() {
            return "%-10s %9d %9d %6d %7d ms %7d ms"
                    .formatted(queue, rate, answered, busy, medianMillis, p99Millis);
        }
    }

    public static void main() throws Exception {
        run(2, IO::println);
        System.exit(0);
    }

    /** The table of the book: 200 and 800 requests per second, each with both queues. */
    static List<Row> run(int seconds, Consumer<String> log) throws Exception {
        log.accept("4 workers, 10 ms per request, %d seconds of load".formatted(seconds));
        log.accept("%-10s %9s %9s %6s %10s %10s".formatted("queue", "requests/s",
                "answered", "busy", "median", "99 %"));
        List<Row> rows = new ArrayList<>();
        for (int rate : new int[] {200, 800}) {
            rows.add(run("unlimited", rate, seconds, new LinkedBlockingQueue<>(), 50));
            log.accept(rows.getLast().toString());
            rows.add(run("16", rate, seconds, new ArrayBlockingQueue<>(16), 50));
            log.accept(rows.getLast().toString());
        }
        return rows;
    }

    /** Sends {@code rate} requests per second for {@code seconds} over {@code clients} connections. */
    static Row run(String name, int rate, int seconds, BlockingQueue<Runnable> queue, int clients)
            throws Exception {
        ThreadPoolExecutor workers = new ThreadPoolExecutor(4, 4, 0,
                TimeUnit.SECONDS, queue);        // rejects with an exception
        AsyncServer server = new AsyncServer(1, workers,
                Map.of(Login.id(KEY), "alice"), 10_000);
        EventLoop loop = new EventLoop("client-loop");
        try {
            AsyncConnection[] connections = new AsyncConnection[clients];
            for (int i = 0; i < connections.length; i++) {
                connections[i] = AsyncConnection.open(loop, server.address(), KEY, 20_000)
                        .get();
            }

            int total = seconds * rate;
            long[] nanos = new long[total];      // stays 0 for a refused request
            List<CompletableFuture<Void>> calls = new ArrayList<>();
            long start = System.nanoTime();
            for (int i = 0; i < total; i++) {
                int n = i;
                long planned = start + i * 1_000_000_000L / rate;
                while (System.nanoTime() < planned) {
                    LockSupport.parkNanos(planned - System.nanoTime());
                }
                calls.add(connections[i % connections.length]
                        .call(Frame.WAIT, Service.millis(10)).thenAccept(f -> {
                            if (f.type() == Frame.OK) {
                                nanos[n] = System.nanoTime() - planned;
                            }
                        }));
            }
            CompletableFuture.allOf(calls.toArray(CompletableFuture[]::new)).get();
            long[] ok = Arrays.stream(nanos).filter(t -> t > 0).sorted().toArray();
            return new Row(name, rate, ok.length, total - ok.length,
                    ok.length == 0 ? 0 : ok[ok.length / 2] / 1_000_000,
                    ok.length == 0 ? 0 : ok[ok.length * 99 / 100] / 1_000_000);
        } finally {
            workers.shutdown();
            server.stop(Duration.ofSeconds(1));
            loop.stop();
        }
    }
}
