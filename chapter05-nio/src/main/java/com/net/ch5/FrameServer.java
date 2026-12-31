package com.net.ch5;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ProtocolException;
import java.net.SocketAddress;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedSelectorException;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Request: a length-prefixed frame with a 4-byte number n. Response: a frame of n
 * bytes. Every connection has limits on size, time and queued output.
 */
public class FrameServer implements Runnable, AutoCloseable {

    static final int MAX_REQUEST = 1024;
    static final int MAX_RESPONSE = 64 * 1024;
    static final int MAX_CONNECTIONS = 1_000;
    static final int HIGH_WATER = 256 * 1024;    // stop reading above this
    static final int LOW_WATER = 64 * 1024;      // and start again below this
    static final long FRAME_NANOS = TimeUnit.SECONDS.toNanos(1);
    static final long WRITE_NANOS = TimeUnit.SECONDS.toNanos(2);
    static final long IDLE_NANOS = TimeUnit.SECONDS.toNanos(3);

    /** The limits on time and connections; the book's values are {@link #DEFAULT}. */
    record Limits(long frameNanos, long writeNanos, long idleNanos, int maxConnections) {
        static final Limits DEFAULT =
                new Limits(FRAME_NANOS, WRITE_NANOS, IDLE_NANOS, MAX_CONNECTIONS);
    }

    record Pending(ByteBuffer bytes, long since) { }

    /** Everything the server knows about one connection; the key's attachment. */
    final class Connection {
        final SocketChannel channel;
        final SelectionKey key;
        final ByteBuffer in = ByteBuffer.allocate(4 + MAX_REQUEST);
        final Deque<Pending> out = new ArrayDeque<>();
        int queued, maxQueued;
        boolean paused;
        long frameSince;                         // 0 when no frame is half read
        long lastRequest = System.nanoTime();

        Connection(SocketChannel channel) throws IOException {
            this.channel = channel;
            try {
                channel.configureBlocking(false);
                channel.setOption(StandardSocketOptions.TCP_NODELAY, true);
                key = channel.register(selector, SelectionKey.OP_READ);
            } catch (IOException e) {
                channel.close();                 // the client has already gone
                throw e;
            }
            key.attach(this);
        }

        void ready() throws IOException {
            if (key.isReadable() && channel.read(in) < 0) {
                close(this, in.position() == 0 ? "end of stream" : "truncated frame");
                return;
            }
            do {
                decode();
                flush();
            } while (!paused && completeFrame()); // a pause may have left frames
            key.interestOps((paused ? 0 : SelectionKey.OP_READ)
                    | (out.isEmpty() ? 0 : SelectionKey.OP_WRITE));
        }

        boolean completeFrame() {
            return in.position() >= 4 && in.position() >= 4 + in.getInt(0);
        }

        void decode() throws IOException {
            in.flip();
            while (!paused && in.remaining() >= 4) {
                int length = in.getInt(in.position());
                if (length != 4) {               // the only valid request length
                    throw new ProtocolException("request length " + length);
                }
                if (in.remaining() < 4 + length) {
                    break;
                }
                in.getInt();
                answer(in.getInt());
                frameSince = 0;                  // this frame is complete
            }
            in.compact();
            boolean half = in.position() > 0 && !completeFrame();
            frameSince = !half ? 0 : frameSince != 0 ? frameSince : System.nanoTime();
        }

        void answer(int n) throws IOException {
            if (n < 0 || n > MAX_RESPONSE) {
                throw new ProtocolException("response length " + n);
            }
            ByteBuffer frame = ByteBuffer.allocate(4 + n).putInt(n).clear();
            lastRequest = System.nanoTime();
            out.add(new Pending(frame, lastRequest));
            queued += frame.remaining();
            maxQueued = Math.max(maxQueued, queued);
            paused = queued > HIGH_WATER;
            requests++;
        }

        void flush() throws IOException {
            while (!out.isEmpty()) {
                ByteBuffer head = out.peek().bytes();
                queued -= channel.write(head);
                if (head.hasRemaining()) {
                    break;                       // the send buffer is full
                }
                out.remove();
            }
            paused = paused && queued > LOW_WATER;
        }

        /** Returns why this connection must end, or null. */
        String expired(long now) {
            if (frameSince != 0 && now - frameSince > limits.frameNanos()) {
                return "frame deadline, " + in.position() + " bytes of a frame";
            }
            if (!out.isEmpty() && now - out.peek().since() > limits.writeNanos()) {
                return "write deadline, " + queued / 1024 + " KiB still queued";
            }
            return out.isEmpty() && now - lastRequest > limits.idleNanos() ? "idle" : null;
        }
    }

    final Selector selector = Selector.open();
    final ServerSocketChannel listener = ServerSocketChannel.open();
    final long started = System.nanoTime();
    final Limits limits;
    final Consumer<String> log;
    // written by the loop thread only, read by whoever reports them
    volatile int connections;
    volatile int refused;
    volatile long requests;

    FrameServer() throws IOException {
        this(Limits.DEFAULT, IO::println);
    }

    FrameServer(Limits limits, Consumer<String> log) throws IOException {
        this.limits = limits;
        this.log = log;
        InetAddress loopback = InetAddress.getLoopbackAddress();
        listener.bind(new InetSocketAddress(loopback, 0), 128);
        listener.configureBlocking(false);
        listener.register(selector, SelectionKey.OP_ACCEPT);
    }

    SocketAddress address() throws IOException {
        return listener.getLocalAddress();
    }

    @Override
    public void run() {
        long nextSweep = System.nanoTime();
        try {
            while (selector.isOpen()) {
                selector.select(this::handle, 100);
                long now = System.nanoTime();
                if (now - nextSweep >= 0) {      // at most ten sweeps a second
                    sweep(now);
                    nextSweep = now + TimeUnit.MILLISECONDS.toNanos(100);
                }
            }
        } catch (ClosedSelectorException _) {
            // close() was called from another thread: the loop ends
        } catch (IOException e) {
            throw new IllegalStateException("the selector failed", e);
        }
    }

    /** Stops the loop and closes the listener; open connections go with the selector. */
    @Override
    public void close() throws IOException {
        selector.close();
        listener.close();
    }

    void handle(SelectionKey key) {
        Connection c = (Connection) key.attachment();
        try {
            if (c == null) {
                accept(key);
            } else {
                c.ready();
            }
        } catch (IOException | RuntimeException e) {
            if (c != null) {
                close(c, e.getMessage() != null ? e.getMessage() : e.toString());
            }
        }
    }

    void accept(SelectionKey door) throws IOException {
        SocketChannel ch;
        while ((ch = next(door)) != null) {
            if (connections >= limits.maxConnections()) {
                refused++;
                ch.close();
            } else {
                new Connection(ch);              // may fail, so count it later
                connections++;
            }
        }
    }

    /** The next client, or null. Without a free descriptor, the door closes. */
    SocketChannel next(SelectionKey door) {
        try {
            return listener.accept();
        } catch (IOException e) {
            door.interestOps(0);                 // the next sweep opens it again
            return null;
        }
    }

    void sweep(long now) {
        for (SelectionKey key : selector.keys()) {
            if (!key.isValid()) {
                continue;
            }
            if (key.attachment() instanceof Connection c) {
                String why = c.expired(now);
                if (why != null) {
                    close(c, why);
                }
            } else {
                key.interestOps(SelectionKey.OP_ACCEPT);
            }
        }
    }

    void close(Connection c, String why) {
        if (!c.channel.isOpen()) {
            return;                              // already closed: count it once
        }
        connections--;
        try {
            c.channel.close();
        } catch (IOException e) {
            // the connection is gone either way
        }
        if (!why.equals("end of stream")) {
            log.accept("%.1f s: closed, %s (most queued: %d KiB)".formatted(
                    (System.nanoTime() - started) / 1e9, why, c.maxQueued / 1024));
        }
    }
}
