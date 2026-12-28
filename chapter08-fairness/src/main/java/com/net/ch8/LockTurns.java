package com.net.ch8;

import java.util.Arrays;
import java.util.concurrent.locks.ReentrantLock;

/** Eight threads want the same lock again and again, for two seconds. */
final class LockTurns {

    static final int THREADS = 8;

    static void main() throws Exception {
        measure("unfair (default)", new ReentrantLock());
        measure("fair", new ReentrantLock(true));
    }

    static void measure(String name, ReentrantLock lock) throws Exception {
        long[] turns = new long[THREADS];
        long[] longest = new long[THREADS];
        long end = System.nanoTime() + 2_000_000_000L;
        Thread[] threads = new Thread[THREADS];
        for (int i = 0; i < THREADS; i++) {
            int me = i;
            threads[i] = Thread.ofPlatform().start(() -> {
                while (System.nanoTime() < end) {
                    long start = System.nanoTime();
                    lock.lock();
                    try {
                        long waited = System.nanoTime() - start;
                        longest[me] = Math.max(longest[me], waited);
                        turns[me]++;
                        work();
                    } finally {
                        lock.unlock();
                    }
                }
            });
        }
        for (Thread t : threads) {
            t.join();
        }
        Arrays.sort(turns);
        IO.println(("%-17s %,9d turns, %,7d to %,7d each, "
                + "longest wait %4.1f ms").formatted(
                name, Arrays.stream(turns).sum(), turns[0], turns[THREADS - 1],
                Arrays.stream(longest).max().getAsLong() / 1e6));
    }

    /** About a microsecond of work under the lock. */
    static void work() {
        long until = System.nanoTime() + 1_000;
        while (System.nanoTime() < until) {
            Thread.onSpinWait();
        }
    }
}
