package com.net.ch8;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/** One client sends 500 requests in one go, then nine others send one each. */
final class OneGreedy {

    static void main() throws Exception {
        for (int limit : new int[] {1_000, 100}) {
            IO.println("a line has " + limit + " places");
            run("one line for all", false, limit);
            run("one line for each", true, limit);
        }
    }

    static void run(String name, boolean fair, int limit) throws Exception {
        FairQueue<Runnable> queue = new FairQueue<>(limit);
        Thread worker = Thread.ofPlatform().daemon().start(() -> work(queue));

        for (int i = 0; i < 500; i++) {
            queue.offer(fair ? "greedy" : "all", () -> { });
        }
        long start = System.nanoTime();
        CountDownLatch done = new CountDownLatch(9);
        AtomicInteger refused = new AtomicInteger();
        for (int i = 1; i <= 9; i++) {
            if (!queue.offer(fair ? "polite " + i : "all", done::countDown)) {
                refused.incrementAndGet();
                done.countDown();
            }
        }
        done.await();
        long ms = (System.nanoTime() - start) / 1_000_000;
        IO.println("  %-18s polite clients: %d refused, the last waited %d ms"
                .formatted(name, refused.get(), ms));
        worker.interrupt();
    }

    static void work(FairQueue<Runnable> queue) {
        try {
            while (true) {
                Thread.sleep(1);                   // the work for one request
                queue.take().run();
            }
        } catch (InterruptedException e) {
            // the measurement is over
        }
    }
}
