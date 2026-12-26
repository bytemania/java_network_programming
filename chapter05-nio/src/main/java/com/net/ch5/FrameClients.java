package com.net.ch5;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;

/** 200 honest clients and five hostile ones against one FrameServer. */
public class FrameClients {

    interface Client {
        void run(Socket s) throws Exception;
    }

    /** What the honest clients saw, and how many connections the server still held. */
    record Result(int honestClients, int answersEach, long slowestMillis, int connectionsLeft) { }

    static void main() throws Exception {
        try (FrameServer server = new FrameServer()) {
            Thread.ofPlatform().daemon().start(server);
            run(server, 200, 100, IO::println);
        }
    }

    /** Runs the clients against a FrameServer, then reports the connections it still holds. */
    static Result run(FrameServer server, int honestClients, int answers,
            Consumer<String> log) throws Exception {
        long worst = attack(address(server), honestClients, answers, log);
        log.accept("connections left: " + server.connections);
        return new Result(honestClients, answers, worst, server.connections);
    }

    /** The book's attack: 200 honest clients with 100 answers each, and five hostile ones. */
    static long attack(InetSocketAddress address) throws Exception {
        return attack(address, 200, 100, IO::println);
    }

    /**
     * Starts the five hostile clients and the honest ones against any server that speaks the
     * protocol, and returns the slowest answer in milliseconds. It returns after every client
     * has ended, and a short pause, so the server has released its connections.
     */
    static long attack(InetSocketAddress address, int honestClients, int answers,
            Consumer<String> log) throws Exception {
        long worst = 0;
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            pool.submit(() -> connect(address, FrameClients::hugeLength));
            pool.submit(() -> connect(address, FrameClients::byteByByte));
            pool.submit(() -> connect(address, FrameClients::neverReads));
            pool.submit(() -> connect(address, FrameClients::readsSlowly));
            pool.submit(() -> connect(address, s -> s.getInputStream().read()));

            List<Future<Long>> honest = new ArrayList<>();
            for (int i = 0; i < honestClients; i++) {
                int seed = i;
                honest.add(pool.submit(() -> honest(address, seed, answers)));
            }
            for (Future<Long> f : honest) {
                worst = Math.max(worst, f.get());
            }
            log.accept(("honest: %d clients, %d answers each, all correct; "
                    + "slowest answer %d ms").formatted(honestClients, answers,
                    worst / 1_000_000));
        }
        Thread.sleep(200);
        return worst / 1_000_000;
    }

    static InetSocketAddress address(FrameServer server) throws IOException {
        return (InetSocketAddress) server.listener.getLocalAddress();
    }

    static Void connect(InetSocketAddress address, Client client) throws Exception {
        try (Socket s = open(address)) {
            client.run(s);
        } catch (IOException _) {
            // the server closed the connection, as it should
        }
        return null;
    }

    static Socket open(InetSocketAddress a) throws IOException {
        return new Socket(a.getAddress(), a.getPort());
    }

    static byte[] request(int n) {
        return ByteBuffer.allocate(8).putInt(4).putInt(n).array();
    }

    static long honest(InetSocketAddress address, int seed, int answers) throws Exception {
        Random random = new Random(seed);
        long worst = 0;
        try (Socket s = open(address)) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            for (int i = 0; i < answers; i++) {
                int n = random.nextInt(FrameServer.MAX_RESPONSE + 1);
                long start = System.nanoTime();
                s.getOutputStream().write(request(n));
                byte[] answer = new byte[in.readInt()];
                in.readFully(answer);
                worst = Math.max(worst, System.nanoTime() - start);
                if (!Arrays.equals(answer, new byte[n])) {
                    throw new IllegalStateException("wrong answer");
                }
            }
        }
        return worst;
    }

    static void hugeLength(Socket s) throws IOException {
        s.getOutputStream().write(new byte[] {0x7f, -1, -1, -1});
        s.getInputStream().read();
    }

    static void byteByByte(Socket s) throws Exception {
        for (byte b : request(10)) {             // slowloris: 8 bytes in 4 seconds
            s.getOutputStream().write(b);
            Thread.sleep(500);
        }
    }

    static void neverReads(Socket s) throws IOException {
        while (true) {
            s.getOutputStream().write(request(FrameServer.MAX_RESPONSE));
        }
    }

    static void readsSlowly(Socket s) throws Exception {
        for (int i = 0; i < 100; i++) {
            s.getOutputStream().write(request(FrameServer.MAX_RESPONSE));
        }
        for (int i = 0; i < 300; i++) {          // one byte every 10 ms
            s.getInputStream().read();
            Thread.sleep(10);
        }
    }
}
