package com.net.ch6;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** The time for 400 tasks that compute, wait, or do both. */
public class PoolSizing {

    static final int TASKS = 400;
    static final int[] SIZES = {4, 8, 16, 40, 100, 0};          // 0: virtual threads

    /** The times in ms of one pool size for tasks that compute, wait, or do both. */
    record Row(int size, long computing, long waiting, long both) {
        String label() {
            return size == 0 ? "virtual, no limit" : String.valueOf(size);
        }

        @Override
        public String toString() {
            return "%-18s %10d ms %10d ms %10d ms".formatted(label(), computing, waiting, both);
        }
    }

    record Findings(int cores, int rounds, List<Row> rows) { }

    public static void main() throws Exception {
        run(SIZES, TASKS, 10, 8, IO::println);
    }

    /**
     * Measures every size. A computing task takes about 2 ms; a waiting task {@code wait} ms;
     * a mixed task computes 2 ms and waits {@code mixedWait} ms. The book uses 10 and 8.
     */
    static Findings run(int[] sizes, int tasks, int wait, int mixedWait, Consumer<String> log)
            throws Exception {
        int cores = Runtime.getRuntime().availableProcessors();
        log.accept(cores + " processors, " + tasks + " tasks");
        int rounds = calibrate();
        log.accept("%-18s %13s %13s %13s".formatted("threads", "2 ms work",
                "%d ms wait".formatted(wait), "2 + %d ms".formatted(mixedWait)));
        List<Row> rows = new ArrayList<>();
        for (int size : sizes) {
            Row row = new Row(size,
                    time(size, tasks, rounds, 0),
                    time(size, tasks, 0, wait),
                    time(size, tasks, rounds, mixedWait));
            rows.add(row);
            log.accept(row.toString());
        }
        return new Findings(cores, rounds, rows);
    }

    /** The estimate of the book: cores x (1 + waiting time / computing time). */
    static int estimate(int cores, double computeMillis, double waitMillis) {
        return (int) Math.round(cores * (1 + waitMillis / computeMillis));
    }

    static long time(int size, int rounds, int wait) throws Exception {
        return time(size, TASKS, rounds, wait);
    }

    /** Runs {@code count} tasks in a pool of {@code size} threads (0: virtual); returns ms. */
    static long time(int size, int count, int rounds, int wait) throws Exception {
        List<Callable<byte[]>> tasks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            tasks.add(() -> {
                byte[] result = work(rounds);
                if (wait > 0) {
                    Thread.sleep(wait);
                }
                return result;
            });
        }
        try (ExecutorService pool = size == 0
                ? Executors.newVirtualThreadPerTaskExecutor()
                : Executors.newFixedThreadPool(size)) {
            long start = System.nanoTime();
            for (var f : pool.invokeAll(tasks)) {
                f.get();
            }
            return (System.nanoTime() - start) / 1_000_000;
        }
    }

    static byte[] work(int rounds) throws NoSuchAlgorithmException {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] block = new byte[1024];
        for (int i = 0; i < rounds; i++) {
            sha.update(block);
        }
        return sha.digest();
    }

    /** How many rounds take 2 ms on one free processor? */
    static int calibrate() throws Exception {
        work(500_000);
        long start = System.nanoTime();
        work(200_000);
        return (int) (200_000 * 2_000_000L / (System.nanoTime() - start));
    }
}
