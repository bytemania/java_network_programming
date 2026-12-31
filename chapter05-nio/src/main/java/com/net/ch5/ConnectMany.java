package com.net.ch5;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.SocketChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Many connects at the same time on one thread, all under one deadline. */
public class ConnectMany {

    record Attempt(String name, InetSocketAddress address) { }

    /** How an attempt ended. */
    enum Status { IMMEDIATE, CONNECTED, FAILED, TIMED_OUT }

    record Outcome(Attempt attempt, Status status, String detail) { }

    static void main() throws Exception {
        run(1_000, IO::println);
    }

    /** Builds the four attempts of the book (open, closed, full backlog, open) and runs them. */
    static List<Outcome> run(long budgetMillis, Consumer<String> log) throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket open = new ServerSocket(0, 50, loopback);
                ServerSocket full = new ServerSocket(0, 1, loopback);
                SocketChannel filler = SocketChannel.open()) {
            filler.connect(full.getLocalSocketAddress());
            int closedPort;
            try (ServerSocket s = new ServerSocket(0, 50, loopback)) {
                closedPort = s.getLocalPort();
            }
            List<Attempt> attempts = new ArrayList<>();
            attempts.add(new Attempt("open port", address(open)));
            attempts.add(new Attempt("closed port",
                    new InetSocketAddress(loopback, closedPort)));
            attempts.add(new Attempt("full backlog", address(full)));
            attempts.add(new Attempt("open port", address(open)));
            return connectAll(attempts, budgetMillis, log);
        }
    }

    static InetSocketAddress address(ServerSocket s) {
        return (InetSocketAddress) s.getLocalSocketAddress();
    }

    static List<Outcome> connectAll(List<Attempt> attempts, long budgetMillis,
            Consumer<String> log) throws IOException {
        List<Outcome> outcomes = new ArrayList<>();
        long start = System.nanoTime();
        long deadline = start + TimeUnit.MILLISECONDS.toNanos(budgetMillis);
        try (Selector selector = Selector.open()) {
            for (Attempt a : attempts) {
                SocketChannel ch = SocketChannel.open();
                ch.configureBlocking(false);
                boolean done = ch.connect(a.address());
                report(log, start, a, "connect returned " + done);
                if (done) {                      // OP_CONNECT would never fire
                    ch.close();
                    outcomes.add(new Outcome(a, Status.IMMEDIATE, "connected at once"));
                } else {
                    ch.register(selector, SelectionKey.OP_CONNECT, a);
                }
            }
            long left;
            while ((left = TimeUnit.NANOSECONDS.toMillis(
                    deadline - System.nanoTime())) > 0) {
                selector.select(key -> outcomes.add(finish(key, log)), left);
                selector.selectNow();            // drops the keys just cancelled
                if (selector.keys().isEmpty()) {
                    return outcomes;
                }
            }
            for (SelectionKey key : selector.keys()) {
                key.channel().close();           // gives up: the kernel stops too
                Attempt a = (Attempt) key.attachment();
                report(log, start, a, "deadline passed, closed");
                outcomes.add(new Outcome(a, Status.TIMED_OUT, "deadline passed"));
            }
        }
        return outcomes;
    }

    static Outcome finish(SelectionKey key, Consumer<String> log) {
        Attempt a = (Attempt) key.attachment();
        try (SocketChannel ch = (SocketChannel) key.channel()) {
            boolean connected = ch.finishConnect();
            report(log, 0, a, "ready, finishConnect returned " + connected);
            return new Outcome(a, connected ? Status.CONNECTED : Status.FAILED,
                    "finishConnect returned " + connected);
        } catch (IOException e) {
            report(log, 0, a, "ready, finishConnect threw: " + e.getMessage());
            return new Outcome(a, Status.FAILED, e.getMessage());
        }
    }

    static void report(Consumer<String> log, long start, Attempt a, String what) {
        String at = start == 0 ? "" : " (%d ms)".formatted(
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        log.accept("%-12s %s%s".formatted(a.name(), what, at));
    }
}
