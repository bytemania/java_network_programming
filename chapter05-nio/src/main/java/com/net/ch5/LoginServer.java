package com.net.ch5;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedSelectorException;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;

/**
 * Requests are one length byte and that many bytes: none is a ping, anything else a
 * password. The answer is one byte. Passwords are checked with Argon2id.
 */
public class LoginServer implements Runnable, AutoCloseable {

    static final byte[] SALT = new SecureRandom().generateSeed(16);
    static final byte[] STORED = argon2("correct horse".getBytes());

    record Answer(SelectionKey key, char value) { }

    /** Ping latencies and login throughput of one configuration. */
    record Measurement(String name, double medianMillis, double p99Millis, double maxMillis,
            int pings, int logins) { }

    final Selector selector = Selector.open();
    final ServerSocketChannel listener = ServerSocketChannel.open();
    final Queue<Answer> answers = new ConcurrentLinkedQueue<>();
    final ExecutorService workers;               // null: check on the loop

    LoginServer(ExecutorService workers) throws IOException {
        this.workers = workers;
        listener.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        listener.configureBlocking(false);
        listener.register(selector, SelectionKey.OP_ACCEPT);
    }

    int port() throws IOException {
        return ((InetSocketAddress) listener.getLocalAddress()).getPort();
    }

    static byte[] argon2(byte[] password) {
        Argon2BytesGenerator generator = new Argon2BytesGenerator();
        generator.init(new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withMemoryAsKB(19 * 1024).withIterations(2).withParallelism(1)
                .withSalt(SALT).build());
        byte[] hash = new byte[32];
        generator.generateBytes(password, hash);
        return hash;
    }

    static char check(byte[] password) {
        return org.bouncycastle.util.Arrays.constantTimeAreEqual(
                STORED, argon2(password)) ? 'y' : 'n';
    }

    @Override
    public void run() {
        try {
            while (selector.isOpen()) {
                selector.select(this::handle);
                Answer a;
                while ((a = answers.poll()) != null) {
                    answer(a.key(), a.value());  // on the loop's thread
                }
            }
        } catch (ClosedSelectorException _) {
            // close() was called from another thread: the loop ends
        } catch (IOException e) {
            throw new IllegalStateException("the selector failed", e);
        }
    }

    /** Stops the loop and closes the listener and every connection. */
    @Override
    public void close() throws IOException {
        selector.close();
        listener.close();
    }

    void handle(SelectionKey key) {
        try {
            if (key.isAcceptable()) {
                SocketChannel ch = listener.accept();
                if (ch == null) {                // the client gave up in the meantime
                    return;
                }
                ch.configureBlocking(false);
                ch.register(selector, SelectionKey.OP_READ, ByteBuffer.allocate(256));
                return;
            }
            ByteBuffer in = (ByteBuffer) key.attachment();
            int n = ((SocketChannel) key.channel()).read(in);
            int whole = 1 + (in.get(0) & 0xff);
            if (n < 0 || in.position() > whole) { // ended, or did not wait
                close(key);
            } else if (in.position() == whole) {
                byte[] password = Arrays.copyOfRange(in.array(), 1, whole);
                in.clear();
                request(key, password);
            }
        } catch (IOException e) {
            if (key.channel() != listener) {     // never close the listener
                close(key);
            }
        }
    }

    void request(SelectionKey key, byte[] password) {
        if (password.length == 0) {
            answer(key, 'p');
        } else if (workers == null) {
            answer(key, check(password));        // every other client waits
        } else {
            key.interestOps(0);                  // no new request until answered
            try {
                workers.execute(() -> {
                    answers.add(new Answer(key, check(password)));
                    selector.wakeup();           // or the answer waits in select
                });
            } catch (RejectedExecutionException e) {
                answer(key, 'b');                // the queue is full: busy
            }
        }
    }

    void answer(SelectionKey key, char value) {
        if (!key.isValid()) {
            return;                              // the connection was closed meanwhile
        }
        try {
            // One byte to a client that waits for it: the send buffer has room.
            ((SocketChannel) key.channel()).write(
                    ByteBuffer.wrap(new byte[] {(byte) value}));
            key.interestOps(SelectionKey.OP_READ);
        } catch (IOException e) {
            close(key);
        }
    }

    static void close(SelectionKey key) {
        try {
            key.channel().close();
        } catch (IOException e) {
            // nothing is left to do for this connection
        }
    }

    static void main() throws Exception {
        runAll(2_000, IO::println);
    }

    /** Warms up, then measures: no logins, logins on the loop, logins on two workers. */
    static List<Measurement> runAll(long millis, Consumer<String> log) throws Exception {
        for (int i = 0; i < 20; i++) {
            check("warm up".getBytes());
        }
        measure("warm-up", null, 1, millis, _ -> { });
        List<Measurement> results = new ArrayList<>();
        results.add(measure("no logins", null, 0, millis, log));
        results.add(measure("checked on the loop", null, 4, millis, log));
        try (ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 0,
                TimeUnit.SECONDS, new ArrayBlockingQueue<>(100))) {
            results.add(measure("checked by 2 workers", pool, 4, millis, log));
        }
        return results;
    }

    static Measurement measure(String name, ExecutorService workers, int logins,
            long millis, Consumer<String> log) throws Exception {
        try (LoginServer server = new LoginServer(workers)) {
            Thread.ofPlatform().daemon().start(server);
            int port = server.port();
            long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
            AtomicInteger done = new AtomicInteger();
            Thread[] clients = new Thread[logins];
            for (int i = 0; i < logins; i++) {
                byte[] request = "?correct horse".getBytes();
                request[0] = (byte) (request.length - 1);
                clients[i] = Thread.ofVirtual().start(() ->
                        calls(port, request, 'y', end, done));
            }
            long[] pings = calls(port, new byte[] {0}, 'p', end, new AtomicInteger());
            for (Thread t : clients) {
                t.join();
            }
            Arrays.sort(pings);
            Measurement m = new Measurement(name, pings[pings.length / 2] / 1e6,
                    pings[pings.length * 99 / 100] / 1e6, pings[pings.length - 1] / 1e6,
                    pings.length, done.get());
            if (!name.equals("warm-up")) {
                log.accept(("%-21s ping median %6.2f ms, p99 %6.2f ms, max %6.2f ms;"
                        + " %3d logins").formatted(name, m.medianMillis(), m.p99Millis(),
                        m.maxMillis(), m.logins()));
            }
            return m;
        }
    }

    /** Sends the request again and again until the end; returns the latencies. */
    static long[] calls(int port, byte[] request, char expected, long end,
            AtomicInteger done) {
        long[] times = new long[10_000];
        int n = 0;
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            while (System.nanoTime() < end && n < times.length) {
                long start = System.nanoTime();
                s.getOutputStream().write(request);
                if (s.getInputStream().read() != expected) {
                    throw new IllegalStateException("unexpected answer");
                }
                times[n++] = System.nanoTime() - start;
                done.incrementAndGet();
                Thread.sleep(expected == 'p' ? 2 : 0);
            }
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
        return Arrays.copyOf(times, n);
    }
}
