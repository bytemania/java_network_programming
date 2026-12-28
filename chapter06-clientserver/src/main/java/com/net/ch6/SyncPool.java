package com.net.ch6;

import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Deque;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** A pool of blocking connections. All of them are logged in as the same user. */
public class SyncPool implements Closeable {

    /** Ping: idle for longer than this, a connection is tested before it is lent. */
    record Settings(int max, Duration borrow, Duration idle, Duration lifetime,
            Duration ping, Duration leak) {

        static Settings of(int max) {
            return new Settings(max, Duration.ofSeconds(2), Duration.ofSeconds(30),
                    Duration.ofMinutes(10), Duration.ofSeconds(1),
                    Duration.ofSeconds(10));
        }

        /** A lifetime that is up to 10 % shorter, so they do not all end together. */
        long randomLifetime() {
            return (long) (lifetime.toNanos()
                    * (1 - ThreadLocalRandom.current().nextDouble(0.1)));
        }
    }

    private record Idle(SyncConnection connection, long end, long since) { }

    /** The right to use a connection until close, which gives it back. */
    final class Lease implements Closeable {
        private final SyncConnection connection;
        private final long end;                  // of the life of the connection
        private final long since = System.nanoTime();
        private final String borrower = Thread.currentThread().getName();
        private final AtomicBoolean returned = new AtomicBoolean();
        private boolean reported;

        private Lease(SyncConnection connection, long end) {
            this.connection = connection;
            this.end = end;
            lent.add(this);
        }

        Frame call(byte type, byte[] payload) throws IOException {
            if (returned.get()) {
                throw new IllegalStateException("the connection was given back");
            }
            return connection.call(type, payload);
        }

        @Override
        public void close() {
            if (!returned.compareAndSet(false, true)) {
                return;                          // the second close does nothing
            }
            lent.remove(this);
            if (connection.usable() && !closed) {
                idle.addFirst(new Idle(connection, end, System.nanoTime()));
                if (closed) {
                    SyncPool.this.close();       // it was closed just now
                }
            } else {
                discard(connection);
            }
            permits.release();                   // last: it is there for the next
        }
    }

    final AtomicInteger opened = new AtomicInteger();
    final AtomicInteger discarded = new AtomicInteger();
    private final InetSocketAddress server;
    private final Ed25519PrivateKeyParameters key;
    private final Settings settings;
    private final Consumer<String> log;
    private final Semaphore permits;
    private final Deque<Idle> idle = new ConcurrentLinkedDeque<>();
    private final Set<Lease> lent = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;

    SyncPool(InetSocketAddress server, Ed25519PrivateKeyParameters key,
            Settings settings) {
        this(server, key, settings, IO::println);
    }

    /** The report of a leak goes to {@code log}; the book prints it. */
    SyncPool(InetSocketAddress server, Ed25519PrivateKeyParameters key,
            Settings settings, Consumer<String> log) {
        this.server = server;
        this.key = key;
        this.settings = settings;
        this.log = log;
        permits = new Semaphore(settings.max, true);     // first come, first served
        Thread.ofVirtual().start(this::maintain);
    }

    /** Waits for a free place, then takes an idle connection or opens a new one. */
    Lease borrow() throws IOException, InterruptedException, TimeoutException {
        if (closed) {
            throw new IOException("the pool is closed");
        }
        if (!permits.tryAcquire(settings.borrow.toNanos(), TimeUnit.NANOSECONDS)) {
            throw new TimeoutException("no connection became free");
        }
        try {
            Idle i;
            while ((i = idle.pollFirst()) != null) {
                if (!expired(i) && alive(i)) {
                    return new Lease(i.connection, i.end);
                }
                discard(i.connection);
            }
            SyncConnection c = new SyncConnection(server, key, 2_000);
            opened.incrementAndGet();
            return new Lease(c, c.created + settings.randomLifetime());
        } catch (IOException | RuntimeException e) {
            permits.release();                   // or the place would be lost
            throw e;
        }
    }

    private boolean expired(Idle i) {
        long now = System.nanoTime();
        return now - i.end > 0 || now - i.since > settings.idle.toNanos();
    }

    private boolean alive(Idle i) {
        return System.nanoTime() - i.since < settings.ping.toNanos()
                || i.connection.ping(200);
    }

    private void discard(SyncConnection c) {
        discarded.incrementAndGet();
        try {
            c.close();
        } catch (IOException e) {
            // it is gone either way
        }
    }

    /** Closes what has expired, and reports leases that nobody gives back. */
    private void maintain() {
        while (!closed) {
            for (Idle i : idle) {
                if (expired(i) && idle.remove(i)) {
                    discard(i.connection);
                }
            }
            for (Lease l : lent) {
                if (!l.reported && System.nanoTime() - l.since
                        > settings.leak.toNanos()) {
                    l.reported = true;
                    log.accept("  possible leak: borrowed by " + l.borrower);
                }
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    int idle() {
        return idle.size();
    }

    @Override
    public void close() {
        closed = true;
        Idle i;
        while ((i = idle.pollFirst()) != null) {
            discard(i.connection);
        }
    }
}
