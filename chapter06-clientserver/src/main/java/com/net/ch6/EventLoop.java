package com.net.ch6;

import java.io.IOException;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** One thread with a selector, a queue of tasks, timers and a pool of buffers. */
final class EventLoop implements Executor {

    /** The attachment of every key. */
    interface Handler {
        void ready(SelectionKey key) throws IOException;

        void failed(Exception e);
    }

    private record Timer(long at, Runnable task) { }

    static final int BUFFERS = 1_000;

    final Selector selector = Selector.open();
    final BufferPool buffers = new BufferPool(Frame.MAX_SIZE, BUFFERS);
    private final Queue<Runnable> tasks = new ConcurrentLinkedQueue<>();
    private final PriorityQueue<Timer> timers =
            new PriorityQueue<>((a, b) -> Long.signum(a.at - b.at));
    private final Consumer<String> errors;
    private final Thread thread;
    private volatile boolean stopped;

    EventLoop(String name) throws IOException {
        this(name, System.err::println);
    }

    /** A task that throws is reported to {@code errors}; the book prints it on System.err. */
    EventLoop(String name, Consumer<String> errors) throws IOException {
        this.errors = errors;
        thread = Thread.ofPlatform().daemon().name(name).unstarted(this::run);
        thread.start();
    }

    /** Runs a task in the loop; may be called from any thread. */
    @Override
    public void execute(Runnable task) {
        tasks.add(task);
        if (Thread.currentThread() != thread) {
            selector.wakeup();
        }
    }

    /** Only for the loop itself. */
    void after(long millis, Runnable task) {
        timers.add(new Timer(System.nanoTime() + millis * 1_000_000, task));
    }

    void stop() {
        stopped = true;
        selector.wakeup();
    }

    private void run() {
        try (selector) {
            while (!stopped) {
                Timer next = timers.peek();
                long wait = next == null ? 0 : Math.max(1,
                        (next.at - System.nanoTime()) / 1_000_000 + 1);
                if (tasks.isEmpty()) {
                    selector.select(this::handle, wait);
                } else {
                    selector.selectNow(this::handle);
                }
                while ((next = timers.peek()) != null
                        && next.at - System.nanoTime() <= 0) {
                    guarded(timers.remove().task);
                }
                for (int n = tasks.size(); n > 0; n--) {   // not those added now
                    guarded(tasks.remove());
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("the selector failed", e);
        }
    }

    private void handle(SelectionKey key) {
        Handler handler = (Handler) key.attachment();
        try {
            handler.ready(key);
        } catch (IOException | RuntimeException e) {
            handler.failed(e);
        }
    }

    private void guarded(Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            errors.accept("task failed: " + e); // the loop must go on
        }
    }
}
