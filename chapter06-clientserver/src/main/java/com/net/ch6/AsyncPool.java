package com.net.ch6;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** The same pool without blocking: who waits is a future in a queue, not a thread. */
public class AsyncPool {

    private record Idle(AsyncConnection connection, long since) { }

    final AtomicInteger opened = new AtomicInteger();
    private final EventLoop loop;
    private final InetSocketAddress server;
    private final Ed25519PrivateKeyParameters key;
    private final SyncPool.Settings settings;
    private final int maxWaiting;

    // Everything below belongs to the loop, so there are no locks.
    private final Deque<Idle> idle = new ArrayDeque<>();
    private final Deque<CompletableFuture<AsyncConnection>> waiting =
            new ArrayDeque<>();
    private int places;                          // idle, lent or being opened
    private boolean closed;

    AsyncPool(EventLoop loop, InetSocketAddress server,
            Ed25519PrivateKeyParameters key, SyncPool.Settings settings,
            int maxWaiting) {
        this.loop = loop;
        this.server = server;
        this.key = key;
        this.settings = settings;
        this.maxWaiting = maxWaiting;
        loop.execute(this::maintain);
    }

    /** Borrows, calls, and gives back when the result is there, good or bad. */
    <T> CompletableFuture<T> with(
            Function<AsyncConnection, CompletableFuture<T>> work) {
        return acquire().thenCompose(c -> {
            CompletableFuture<T> result;
            try {
                result = work.apply(c);
            } catch (RuntimeException e) {
                result = CompletableFuture.failedFuture(e);
            }
            return result.whenComplete((value, e) -> release(c));
        });
    }

    CompletableFuture<AsyncConnection> acquire() {
        CompletableFuture<AsyncConnection> f = new CompletableFuture<>();
        loop.execute(() -> {
            prune();
            if (closed) {
                f.completeExceptionally(new IOException("the pool is closed"));
            } else if (!idle.isEmpty()) {
                hand(idle.pollFirst().connection, f);
            } else if (places < settings.max()) {
                open(f);
            } else if (waiting.size() < maxWaiting) {
                waiting.addLast(f);
                loop.after(settings.borrow().toMillis(), () -> {
                    if (waiting.remove(f)) {
                        f.completeExceptionally(
                                new TimeoutException("no connection became free"));
                    }
                });
            } else {
                f.completeExceptionally(
                        new RejectedExecutionException("too many are waiting"));
            }
        });
        return f;
    }

    void release(AsyncConnection c) {
        loop.execute(() -> {
            long age = System.nanoTime() - c.created;
            if (closed || !c.usable() || age > settings.lifetime().toNanos()) {
                c.close();
                places--;
                replace();
            } else if (!waiting.isEmpty()) {
                hand(c, waiting.pollFirst());
            } else {
                idle.addFirst(new Idle(c, System.nanoTime()));
            }
        });
    }

    /** If the borrower has given up in the meantime, the connection comes back. */
    private void hand(AsyncConnection c, CompletableFuture<AsyncConnection> f) {
        if (!f.complete(c)) {
            release(c);
        }
    }

    private void open(CompletableFuture<AsyncConnection> f) {
        places++;
        AsyncConnection.open(loop, server, key, 2_000).whenComplete((c, e) -> {
            if (e == null) {
                opened.incrementAndGet();
                hand(c, f);
            } else {
                places--;
                f.completeExceptionally(e);
                replace();                       // the others may have more luck
            }
        });
    }

    /** A place has become free: open a connection for the first who waits. */
    private void replace() {
        if (!closed && !waiting.isEmpty() && places < settings.max()) {
            open(waiting.pollFirst());
        }
    }

    private void prune() {
        long now = System.nanoTime();
        idle.removeIf(i -> {
            boolean end = !i.connection.usable()
                    || now - i.since > settings.idle().toNanos();
            if (end) {
                i.connection.close();
                places--;
            }
            return end;
        });
    }

    private void maintain() {
        prune();
        if (!closed) {
            loop.after(100, this::maintain);
        }
    }

    void close() {
        loop.execute(() -> {
            closed = true;
            idle.forEach(i -> i.connection.close());
            idle.clear();
            waiting.forEach(f -> f.completeExceptionally(
                    new IOException("the pool is closed")));
            waiting.clear();
        });
    }
}
