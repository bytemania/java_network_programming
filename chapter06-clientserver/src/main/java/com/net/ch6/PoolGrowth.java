package com.net.ch6;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

/** How a ThreadPoolExecutor grows, refuses, blocks itself and remembers. */
public class PoolGrowth {

    /** The state of a pool right after {@code execute} for one task. */
    record Step(int task, int threads, int queued, boolean rejected) {
        @Override
        public String toString() {
            return "  task %d: threads %d, queued %d%s"
                    .formatted(task, threads, queued, rejected ? "  rejected" : "");
        }
    }

    /** The three traps: what the nested task found, what the next task found, how one ended. */
    record Traps(String nested, String user, Future.State lost) { }

    record Findings(List<Step> bounded, List<Step> unbounded, List<String> policies,
            Traps traps) { }

    public static void main() throws Exception {
        run(500, IO::println);
    }

    static Findings run(int nestedMillis, Consumer<String> log) throws Exception {
        log.accept("core 2, maximum 4, queue of 3");
        List<Step> bounded = fill(new ThreadPoolExecutor(2, 4, 10, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(3)), 8, log);
        log.accept("core 2, maximum 4, queue without a limit");
        List<Step> unbounded = fill(new ThreadPoolExecutor(2, 4, 10, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>()), 8, log);

        log.accept("one thread, queue of 1, three tasks");
        List<String> policies = new ArrayList<>();
        policies.add(policy("AbortPolicy", new ThreadPoolExecutor.AbortPolicy()));
        policies.add(policy("CallerRunsPolicy", new ThreadPoolExecutor.CallerRunsPolicy()));
        policies.add(policy("DiscardPolicy", new ThreadPoolExecutor.DiscardPolicy()));
        policies.add(policy("DiscardOldestPolicy", new ThreadPoolExecutor.DiscardOldestPolicy()));
        policies.forEach(log);

        Traps traps = traps(nestedMillis, log);
        return new Findings(bounded, unbounded, policies, traps);
    }

    static Traps traps(int nestedMillis, Consumer<String> log) throws Exception {
        try (ExecutorService one = Executors.newFixedThreadPool(1)) {
            Future<String> outer = one.submit(() -> {
                Future<String> inner = one.submit(() -> "done");
                try {
                    return inner.get(nestedMillis, TimeUnit.MILLISECONDS);
                } catch (TimeoutException e) {
                    return "waits for a task that waits for its thread";
                }
            });
            String nested = outer.get();
            log.accept("a task needs its own pool: " + nested);

            ThreadLocal<String> user = new ThreadLocal<>();
            one.submit(() -> user.set("alice")).get();
            String found = one.submit(user::get).get();
            log.accept("the next task finds the user " + found);

            Future<?> lost = one.submit(() -> {
                throw new IllegalStateException("nobody asks for me");
            });
            while (!lost.isDone()) {
                Thread.onSpinWait();
            }
            log.accept("a task that threw: " + lost.state() + ", and nothing was printed");
            return new Traps(nested, found, lost.state());
        }
    }

    /** Gives the pool {@code tasks} tasks that do not end, and shows how it grows. */
    static List<Step> fill(ThreadPoolExecutor pool, int tasks, Consumer<String> log) {
        CountDownLatch end = new CountDownLatch(1);
        List<Step> steps = new ArrayList<>();
        for (int i = 1; i <= tasks; i++) {
            boolean rejected = false;
            try {
                pool.execute(() -> await(end));
            } catch (RejectedExecutionException e) {
                rejected = true;
            }
            Step step = new Step(i, pool.getPoolSize(), pool.getQueue().size(), rejected);
            steps.add(step);
            log.accept(step.toString());
        }
        end.countDown();
        pool.close();
        return steps;
    }

    /** One thread busy, a queue of one, and two more tasks, B and C; returns the line of the book. */
    static String policy(String name, RejectedExecutionHandler handler) {
        CountDownLatch end = new CountDownLatch(1);
        Thread caller = Thread.currentThread();
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        try (ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 1, 0,
                TimeUnit.SECONDS, new ArrayBlockingQueue<>(1), handler)) {
            pool.execute(() -> await(end));
            for (String task : new String[] {"B", "C"}) {
                try {
                    pool.execute(() -> log.add(task + " in "
                            + (Thread.currentThread() == caller ? "the caller" : "the pool")));
                } catch (RejectedExecutionException e) {
                    log.add(task + " rejected");
                }
            }
            end.countDown();
        }
        return "  %-21s%s".formatted(name, String.join(", ", log));
    }

    static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
