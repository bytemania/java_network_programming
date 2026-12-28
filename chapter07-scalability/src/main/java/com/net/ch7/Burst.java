package com.net.ch7;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.CountDownLatch;

/** 1000 clients connect at the same moment. How long does connect take? */
final class Burst {

    /** Argument: the number of clients. */
    static void main(String[] args) throws Exception {
        int clients = args.length > 0 ? Integer.parseInt(args[0]) : 1_000;
        burst("the loop only accepts", 0, clients);
        burst("the loop needs 2 ms for each client", 2, clients);
    }

    static void burst(String name, int millisPerClient, int clients)
            throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        ServerSocket listener = new ServerSocket(0, 1024, loopback);
        Thread.ofPlatform().daemon().start(() -> accept(listener, millisPerClient));
        InetSocketAddress server =
                new InetSocketAddress(loopback, listener.getLocalPort());

        Map<String, Integer> results = new ConcurrentSkipListMap<>();
        CountDownLatch done = new CountDownLatch(clients);
        for (int i = 0; i < clients; i++) {
            Thread.ofPlatform().start(() -> {
                results.merge(connect(server), 1, Integer::sum);
                done.countDown();
            });
        }
        done.await();
        IO.println(name);
        results.forEach((k, n) -> IO.println("  %-28s %4d clients".formatted(k, n)));
        listener.close();
    }

    static String connect(InetSocketAddress server) {
        long start = System.nanoTime();
        String result = "connected";
        try (Socket s = new Socket()) {
            s.setSoLinger(true, 0);              // leaves no TIME_WAIT behind
            s.connect(server);
        } catch (IOException e) {
            result = "failed";
        }
        return result + " after about %.0f s".formatted(
                (System.nanoTime() - start) / 1e9);
    }

    static void accept(ServerSocket listener, int millisPerClient) {
        try {
            while (true) {
                listener.accept().close();
                Thread.sleep(millisPerClient);   // for example, a login
            }
        } catch (IOException | InterruptedException e) {
            // the measurement is over
        }
    }
}
