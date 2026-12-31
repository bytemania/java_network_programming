package com.net.ch6;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.channels.SelectionKey;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** Event loops move the bytes, a bounded pool of workers does the blocking work. */
public class AsyncServer {

    /** A connection needs one buffer at most, so there is always one for it. */
    static final int MAX_CLIENTS = EventLoop.BUFFERS;

    final EventLoop[] loops;
    final AtomicInteger clients = new AtomicInteger();
    final AtomicInteger accepted = new AtomicInteger();
    final AtomicInteger refused = new AtomicInteger();
    private final ServerSocketChannel listener = ServerSocketChannel.open();
    private final Executor workers;
    private final Map<String, String> users;
    private final int idleMillis;
    private final Set<FrameConnection> open = ConcurrentHashMap.newKeySet();

    AsyncServer(int loopCount, Executor workers, Map<String, String> users,
            int idleMillis) throws IOException {
        this.workers = workers;
        this.users = users;
        this.idleMillis = idleMillis;
        loops = new EventLoop[loopCount];
        for (int i = 0; i < loopCount; i++) {
            loops[i] = new EventLoop("server-loop-" + i);
        }
        InetAddress loopback = InetAddress.getLoopbackAddress();
        listener.bind(new InetSocketAddress(loopback, 0), 128);
        listener.configureBlocking(false);
        listener.register(loops[0].selector, SelectionKey.OP_ACCEPT, new Acceptor());
        loops[0].selector.wakeup();
    }

    InetSocketAddress address() throws IOException {
        return (InetSocketAddress) listener.getLocalAddress();
    }

    /** Runs in the first loop and deals the connections out to all of them. */
    private final class Acceptor implements EventLoop.Handler {
        @Override
        public void ready(SelectionKey key) throws IOException {
            SocketChannel ch;
            while ((ch = next(key)) != null) {
                if (clients.incrementAndGet() > MAX_CLIENTS) {
                    clients.decrementAndGet();
                    refuse(ch);
                    continue;
                }
                SocketChannel channel = ch;
                EventLoop loop = loops[accepted.getAndIncrement() % loops.length];
                loop.execute(() -> new Session(loop, channel));
            }
        }

        /** The next client, or null. Without a free descriptor, the door closes. */
        private SocketChannel next(SelectionKey door) {
            try {
                return listener.accept();
            } catch (IOException e) {
                door.interestOps(0);
                loops[0].after(100, () -> {
                    if (door.isValid()) {            // the server may have stopped
                        door.interestOps(SelectionKey.OP_ACCEPT);
                    }
                });
                return null;
            }
        }

        private void refuse(SocketChannel ch) throws IOException {
            try (ch) {
                ch.write(new Frame(0, Frame.BUSY, new byte[0]).encode());
            }
        }

        @Override
        public void failed(Exception e) {
            // one accept failed; the listener goes on
        }
    }

    /** What the server knows about one client. */
    private final class Session implements FrameConnection.Listener {
        private final byte[] challenge = Login.challenge();
        private String user;                     // null until the login
        private long last = System.nanoTime();   // the last complete frame

        Session(EventLoop loop, SocketChannel channel) {
            try {
                FrameConnection c = new FrameConnection(loop, channel, this);
                open.add(c);
                c.send(new Frame(0, Frame.CHALLENGE, challenge));
                loop.after(Math.min(idleMillis, 1_000), () -> check(c));
            } catch (IOException e) {
                clients.decrementAndGet();
                System.err.println("connection failed: " + e.getMessage());
            }
        }

        /** Ends idle clients, logins that never come, and frames without an end. */
        private void check(FrameConnection c) {
            long left = idleMillis - (System.nanoTime() - last) / 1_000_000;
            if (c.late() || c.busy == 0 && left <= 0) {
                c.close(new TimeoutException(c.late() ? "half a frame" : "idle"));
            } else if (!c.closed) {
                c.loop.after(Math.clamp(left, 100, 1_000), () -> check(c));
            }
        }

        @Override
        public void frame(FrameConnection c, Frame f) {
            last = System.nanoTime();
            if (user == null) {                  // a fraction of a millisecond
                user = f.type() != Frame.LOGIN ? null
                        : Login.verify(users, challenge, f.payload());
                c.send(new Frame(f.id(), user == null ? Frame.FAILED : Frame.OK,
                        new byte[0]));
                if (user == null) {
                    c.finish();
                }
                return;
            }
            c.busy++;
            try {
                workers.execute(() -> {
                    Frame answer = Service.answer(f, user);
                    c.loop.execute(() -> done(c, answer));     // back to the loop
                });
            } catch (RejectedExecutionException e) {
                refused.incrementAndGet();
                done(c, new Frame(f.id(), Frame.BUSY, new byte[0]));
            }
        }

        private void done(FrameConnection c, Frame answer) {
            c.busy--;
            last = System.nanoTime();
            c.send(answer);
        }

        @Override
        public void closed(FrameConnection c, Exception why) {
            open.remove(c);
            clients.decrementAndGet();
        }
    }

    /** Finishes the requests that have arrived; returns how many clients were cut. */
    int stop(Duration limit) throws IOException, InterruptedException {
        listener.close();
        for (FrameConnection c : open) {
            c.loop.execute(c::finish);
        }
        long end = System.nanoTime() + limit.toNanos();
        while (!open.isEmpty() && System.nanoTime() < end) {
            Thread.sleep(10);
        }
        int cut = open.size();
        for (FrameConnection c : open) {
            c.loop.execute(() -> c.close(null));
        }
        for (EventLoop loop : loops) {
            loop.execute(loop::stop);            // after the tasks before it
        }
        return cut;
    }

    /** Starts a server with two loops and four workers, makes three calls, and stops it. */
    public static void main() throws Exception {
        Ed25519PrivateKeyParameters key = Login.newKey();
        try (var workers = Executors.newFixedThreadPool(4)) {
            AsyncServer server = new AsyncServer(2, workers, Map.of(Login.id(key), "alice"),
                    5_000);
            IO.println("listening on " + server.address() + ", 2 loops, 4 workers");
            try (SyncConnection c = new SyncConnection(server.address(), key, 5_000)) {
                IO.println("PING   -> " + name(c.call(Frame.PING, new byte[0]).type()));
                IO.println("WHOAMI -> " + new String(c.call(Frame.WHOAMI, new byte[0]).payload()));
                long start = System.nanoTime();
                c.call(Frame.WAIT, Service.millis(50));
                IO.println("WAIT 50 ms -> OK after %d ms"
                        .formatted((System.nanoTime() - start) / 1_000_000));
            }
            IO.println("stop: %d clients cut".formatted(server.stop(Duration.ofSeconds(1))));
        }
    }

    private static String name(byte type) {
        return type == Frame.OK ? "OK" : type == Frame.BUSY ? "BUSY" : "type " + type;
    }
}
