package com.net.ch6;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** A blocking server. The executor decides which thread serves a connection. */
public class SyncServer {

    final ServerSocket listener;
    final AtomicInteger accepted = new AtomicInteger();
    private final Executor executor;
    private final Map<String, String> users;
    private final int idleMillis;
    private final Set<Socket> open = ConcurrentHashMap.newKeySet();
    private volatile boolean stopping;

    SyncServer(Executor executor, Map<String, String> users, int idleMillis)
            throws IOException {
        this.executor = executor;
        this.users = users;
        this.idleMillis = idleMillis;
        listener = new ServerSocket(0, 128, InetAddress.getLoopbackAddress());
        Thread.ofPlatform().daemon().name("acceptor").start(this::accept);
    }

    InetSocketAddress address() {
        return (InetSocketAddress) listener.getLocalSocketAddress();
    }

    private void accept() {
        while (!stopping) {
            try {
                Socket s = listener.accept();
                accepted.incrementAndGet();
                open.add(s);
                try {
                    executor.execute(() -> handle(s));
                } catch (RejectedExecutionException e) {
                    refuse(s);
                }
            } catch (IOException e) {        // closed, or no descriptor is free
                LockSupport.parkNanos(100_000_000);
            }
        }
    }

    /** An overloaded server says so, instead of leaving the client to wait. */
    private void refuse(Socket s) throws IOException {
        open.remove(s);
        try (s) {
            s.getOutputStream().write(new Frame(0, Frame.BUSY, new byte[0])
                    .encode().array());
        }
    }

    private void handle(Socket s) {
        try (s) {
            s.setTcpNoDelay(true);
            s.setSoTimeout(idleMillis);
            byte[] challenge = Login.challenge();
            send(s, new Frame(0, Frame.CHALLENGE, challenge));
            Frame login = Frame.read(s.getInputStream());
            String user = login == null || login.type() != Frame.LOGIN ? null
                    : Login.verify(users, challenge, login.payload());
            byte result = user == null ? Frame.FAILED : Frame.OK;
            send(s, new Frame(0, result, new byte[0]));
            Frame request;
            while (user != null
                    && (request = Frame.read(s.getInputStream())) != null) {
                send(s, Service.answer(request, user));
            }
        } catch (IOException e) {
            // idle too long, a broken frame, or the client is gone
        } finally {
            open.remove(s);
        }
    }

    private static void send(Socket s, Frame f) throws IOException {
        s.getOutputStream().write(f.encode().array());
    }

    /** Finishes the requests that have arrived; returns how many had to be cut. */
    int stop(Duration limit) throws IOException, InterruptedException {
        stopping = true;
        listener.close();
        for (Socket s : open) {
            try {
                s.shutdownInput();               // the next read sees the end
            } catch (IOException e) {
                // this connection has just been closed
            }
        }
        long end = System.nanoTime() + limit.toNanos();
        while (!open.isEmpty() && System.nanoTime() < end) {
            Thread.sleep(10);
        }
        int cut = 0;
        for (Socket s : open) {
            s.close();
            cut++;
        }
        return cut;
    }

    /** Starts a server on virtual threads, talks to it once with raw frames, and stops it. */
    public static void main() throws Exception {
        Ed25519PrivateKeyParameters key = Login.newKey();
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            SyncServer server = new SyncServer(threads, Map.of(Login.id(key), "alice"), 5_000);
            IO.println("listening on " + server.address());
            try (Socket s = new Socket(server.address().getAddress(), server.address().getPort())) {
                Frame challenge = Frame.read(s.getInputStream());
                IO.println("server -> 0 CHALLENGE, %d bytes".formatted(challenge.payload().length));
                s.getOutputStream().write(new Frame(0, Frame.LOGIN,
                        Login.answer(key, challenge.payload())).encode().array());
                IO.println("server -> 0 " + name(Frame.read(s.getInputStream()).type()));
                for (Frame request : new Frame[]{
                        new Frame(1, Frame.PING, new byte[0]),
                        new Frame(2, Frame.WHOAMI, new byte[0]),
                        new Frame(3, Frame.WAIT, Service.millis(50))}) {
                    s.getOutputStream().write(request.encode().array());
                    Frame answer = Frame.read(s.getInputStream());
                    IO.println("request %d -> %s, %d payload bytes".formatted(
                            answer.id(), name(answer.type()), answer.payload().length));
                }
            }
            IO.println("stop: %d connections cut".formatted(server.stop(Duration.ofSeconds(1))));
        }
    }

    private static String name(byte type) {
        return switch (type) {
            case Frame.OK -> "OK";
            case Frame.BUSY -> "BUSY";
            case Frame.FAILED -> "FAILED";
            default -> "type " + type;
        };
    }
}
