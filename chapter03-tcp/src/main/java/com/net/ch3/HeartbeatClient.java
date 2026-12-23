package com.net.ch3;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import jdk.net.ExtendedSocketOptions;

/** A client connection with TCP keep-alive and an application heartbeat. */
public final class HeartbeatClient implements AutoCloseable {

    static final long INTERVAL_NS = 1_000_000_000L; // PING after 1 s of silence
    static final int TIMEOUT_MS = 3_000;            // dead after 3 s without a reply

    private final long start = System.nanoTime();
    private final Socket socket = new Socket();
    private final long intervalNs;
    private final int timeoutMs;
    private final Consumer<String> sink;
    private final OutputStream out;
    private final BufferedReader in;
    private final Object writeLock = new Object();
    private final BlockingQueue<String> replies = new LinkedBlockingQueue<>();
    private final ScheduledExecutorService timer =
            Executors.newSingleThreadScheduledExecutor();
    private final AtomicBoolean closed = new AtomicBoolean();
    private volatile long lastSent = System.nanoTime();

    public HeartbeatClient(InetSocketAddress server) throws IOException {
        this(server, INTERVAL_NS, TIMEOUT_MS, IO::println);
    }

    /** Like the public constructor, with its own timings and a place for the log. */
    HeartbeatClient(InetSocketAddress server, long intervalNs, int timeoutMs,
            Consumer<String> sink) throws IOException {
        this.intervalNs = intervalNs;
        this.timeoutMs = timeoutMs;
        this.sink = sink;
        try {
            socket.connect(server, timeoutMs);
            configureKeepAlive(socket);
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(timeoutMs);      // the heartbeat deadline
            out = socket.getOutputStream();
            in = new BufferedReader(new InputStreamReader(
                    socket.getInputStream(), StandardCharsets.US_ASCII));
        } catch (IOException e) {
            close();
            throw e;
        }
        log("connected from port " + socket.getLocalPort() + ", keep-alive "
                + socket.getOption(ExtendedSocketOptions.TCP_KEEPIDLE) + " s");
        Thread.ofPlatform().daemon().name("reader").start(this::readLoop);
        long tick = Math.max(10, intervalNs / 4_000_000);   // 250 ms for a 1 s interval
        timer.scheduleWithFixedDelay(this::heartbeat, tick, tick,
                TimeUnit.MILLISECONDS);
    }

    /** Sends one request and waits for its reply. */
    public String request(String text) throws IOException, InterruptedException {
        send(text);
        String reply = replies.poll(timeoutMs, TimeUnit.MILLISECONDS);
        if (reply == null) {
            throw new SocketTimeoutException("no reply to " + text);
        }
        log("<- " + reply);
        return reply;
    }

    public boolean isOpen() {
        return !closed.get();
    }

    private void send(String line) throws IOException {
        byte[] bytes = (line + "\n").getBytes(StandardCharsets.US_ASCII);
        synchronized (writeLock) {               // one message, one write
            out.write(bytes);
            lastSent = System.nanoTime();
            log("-> " + line);
        }
    }

    /** Runs every quarter interval: sends a PING if nothing was sent for a whole one. */
    private void heartbeat() {
        if (System.nanoTime() - lastSent >= intervalNs) {
            try {
                send("PING");
            } catch (IOException e) {
                lost("PING failed: " + e.getMessage());
            }
        }
    }

    /** Receives every message; any message, PONG or reply, proves the peer alive. */
    private void readLoop() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.equals("PONG")) {
                    log("<- PONG");
                } else {
                    replies.add(line);
                    if (line.equals("BYE")) {
                        return;
                    }
                }
            }
            lost("server closed the connection");
        } catch (SocketTimeoutException e) {
            lost("nothing received for " + timeoutMs
                    + " ms: server declared dead, closing");
        } catch (IOException e) {
            lost(e.getMessage());                // also our own close: not logged
        }
    }

    private void lost(String why) {
        if (shutDown()) {
            log("connection lost: " + why);
        }
    }

    @Override
    public void close() {
        shutDown();
    }

    /** Stops the heartbeat and closes the socket once; true for the first caller. */
    private boolean shutDown() {
        if (!closed.compareAndSet(false, true)) {
            return false;
        }
        timer.shutdownNow();
        try {
            socket.close();                      // also unblocks the reader
        } catch (IOException e) {
            // nothing left to do
        }
        return true;
    }

    /** Kernel probes after 30 s of silence, every 5 s, at most 4 unanswered. */
    static void configureKeepAlive(Socket s) throws IOException {
        s.setKeepAlive(true);
        if (s.supportedOptions().contains(ExtendedSocketOptions.TCP_KEEPIDLE)) {
            s.setOption(ExtendedSocketOptions.TCP_KEEPIDLE, 30);
            s.setOption(ExtendedSocketOptions.TCP_KEEPINTERVAL, 5);
            s.setOption(ExtendedSocketOptions.TCP_KEEPCOUNT, 4);
        }
    }

    private void log(String message) {
        double seconds = (System.nanoTime() - start) / 1e9;
        sink.accept("%5.1f s  %s".formatted(seconds, message));
    }

    /** Usage: HeartbeatClient [port [idle-seconds]]; defaults 5050 and 3. */
    static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 5050;
        int idleSeconds = args.length > 1 ? Integer.parseInt(args[1]) : 3;
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (HeartbeatClient client =
                new HeartbeatClient(new InetSocketAddress(loopback, port))) {
            client.request("HELLO 1");
            client.request("HELLO 2");
            Thread.sleep(idleSeconds * 1_000L);  // idle: only heartbeats flow
            if (client.isOpen()) {
                client.request("BYE");
            }
        }
    }
}
