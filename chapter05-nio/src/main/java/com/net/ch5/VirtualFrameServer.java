package com.net.ch5;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ProtocolException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/** The protocol and the limits of FrameServer, with one virtual thread per client. */
public class VirtualFrameServer implements Runnable, AutoCloseable {

    final ServerSocket listener =
            new ServerSocket(0, 128, InetAddress.getLoopbackAddress());
    final FrameServer.Limits limits;
    final Consumer<String> log;
    final Semaphore free;
    final ScheduledThreadPoolExecutor timer = new ScheduledThreadPoolExecutor(1,
            Thread.ofPlatform().daemon().factory());
    final Set<Socket> open = ConcurrentHashMap.newKeySet();
    final long started = System.nanoTime();
    final AtomicInteger refused = new AtomicInteger();
    final AtomicLong requests = new AtomicLong();

    VirtualFrameServer() throws IOException {
        this(FrameServer.Limits.DEFAULT, IO::println);
    }

    VirtualFrameServer(FrameServer.Limits limits, Consumer<String> log) throws IOException {
        this.limits = limits;
        this.log = log;
        this.free = new Semaphore(limits.maxConnections());
        timer.setRemoveOnCancelPolicy(true);     // do not collect old alarms
    }

    SocketAddress address() {
        return listener.getLocalSocketAddress();
    }

    /** The connections that are being served now. */
    int connections() {
        return limits.maxConnections() - free.availablePermits();
    }

    @Override
    public void run() {
        try {
            while (true) {
                Socket s = listener.accept();
                if (free.tryAcquire()) {
                    open.add(s);
                    Thread.ofVirtual().start(() -> handle(s));
                } else {
                    refused.incrementAndGet();
                    s.close();
                }
            }
        } catch (IOException e) {
            if (!listener.isClosed()) {
                throw new IllegalStateException("the listener failed", e);
            }                                    // close() was called: the loop ends
        }
    }

    /** Stops accepting, closes every open connection, and stops the alarms. */
    @Override
    public void close() throws IOException {
        listener.close();
        for (Socket s : open) {
            closeQuietly(s);
        }
        timer.shutdownNow();
    }

    void handle(Socket s) {
        try (s) {
            serve(s);
        } catch (IOException e) {
            log.accept("%.1f s: closed, %s".formatted(
                    (System.nanoTime() - started) / 1e9, e.getMessage()));
        } finally {
            open.remove(s);
            free.release();
        }
    }

    void serve(Socket s) throws IOException {
        s.setTcpNoDelay(true);
        byte[] request = new byte[8];
        ByteBuffer view = ByteBuffer.wrap(request);
        while (true) {
            int got = first(s, request);
            if (got < 0) {
                return;                          // end of stream between requests
            }
            long deadline = System.nanoTime() + limits.frameNanos();
            fill(s, request, got, 4, deadline);
            if (view.getInt(0) != 4) {
                throw new ProtocolException("request length " + view.getInt(0));
            }
            fill(s, request, 4, 8, deadline);
            answer(s, view.getInt(4));
            requests.incrementAndGet();
        }
    }

    /** Waits for the first bytes of a request, up to the idle limit. */
    int first(Socket s, byte[] buf) throws IOException {
        s.setSoTimeout((int) TimeUnit.NANOSECONDS.toMillis(limits.idleNanos()));
        try {
            return s.getInputStream().read(buf, 0, 4);
        } catch (SocketTimeoutException _) {
            throw new ProtocolException("idle");
        }
    }

    /** Reads up to index end. The timeout shrinks: all reads share one deadline. */
    void fill(Socket s, byte[] buf, int from, int end, long deadline)
            throws IOException {
        for (int at = from; at < end; ) {
            long left = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
            int n = 0;
            try {
                s.setSoTimeout((int) Math.max(1, left));
                n = left <= 0 ? 0 : s.getInputStream().read(buf, at, end - at);
            } catch (SocketTimeoutException _) {
                left = 0;
            }
            if (n < 0) {
                throw new ProtocolException("truncated frame");
            }
            at += n;
            if (left <= 0) {
                throw new ProtocolException("frame deadline, " + at
                        + " bytes of a frame");
            }
        }
    }

    /** A write has no timeout: an alarm closes the socket under it. */
    void answer(Socket s, int n) throws IOException {
        if (n < 0 || n > FrameServer.MAX_RESPONSE) {
            throw new ProtocolException("response length " + n);
        }
        byte[] frame = ByteBuffer.allocate(4 + n).putInt(n).array();
        ScheduledFuture<?> alarm = timer.schedule(() -> closeQuietly(s),
                limits.writeNanos(), TimeUnit.NANOSECONDS);
        try {
            s.getOutputStream().write(frame);
        } catch (IOException e) {
            throw alarm.getDelay(TimeUnit.NANOSECONDS) > 0 ? e
                    : new ProtocolException("write deadline");
        } finally {
            alarm.cancel(false);
        }
    }

    static void closeQuietly(Socket s) {
        try {
            s.close();
        } catch (IOException e) {
            // the connection is gone either way
        }
    }

    static void main() throws Exception {
        try (VirtualFrameServer server = new VirtualFrameServer()) {
            Thread.ofPlatform().daemon().start(server);
            FrameClients.attack((InetSocketAddress) server.address());
            IO.println("connections left: " + server.connections());
        }
    }
}
