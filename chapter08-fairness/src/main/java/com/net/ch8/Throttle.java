package com.net.ch8;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.TimeUnit;

/** Slows down a client by reading more slowly. Nothing is refused. */
final class Throttle {

    static final int MB = 1_000_000;

    static void main() throws Exception {
        IO.println("            greedy client   polite client");
        measure("no limit", 1e15);
        measure("2 MB/s each", 2 * MB);
    }

    static void measure(String name, double rate) throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback);
             Socket greedy = new Socket(loopback, listener.getLocalPort());
             Socket a = listener.accept();
             Socket polite = new Socket(loopback, listener.getLocalPort());
             Socket b = listener.accept()) {
            long[] received = new long[2];
            Thread.ofVirtual().start(() -> send(greedy, 0));
            Thread.ofVirtual().start(() -> send(polite, 100));      // 1 MB/s
            Thread.ofVirtual().start(() -> receive(a, rate, received, 0));
            Thread.ofVirtual().start(() -> receive(b, rate, received, 1));
            Thread.sleep(5_000);
            IO.println("%-12s %8.1f MB/s  %8.1f MB/s".formatted(name,
                    received[0] / 5.0 / MB, received[1] / 5.0 / MB));
        }
    }

    static void receive(Socket s, double rate, long[] received, int index) {
        TokenBucket bucket = new TokenBucket(rate, rate / 10, System.nanoTime());
        try (InputStream in = s.getInputStream()) {
            byte[] buffer = new byte[16 * 1024];
            for (int n; (n = in.read(buffer)) > 0; ) {
                received[index] += n;
                TimeUnit.NANOSECONDS.sleep(bucket.take(n, System.nanoTime()));
            }
        } catch (IOException | InterruptedException e) {
            // the measurement is over
        }
    }

    /** Sends 100 kB, waits, and so on. */
    static void send(Socket s, int pause) {
        try {
            while (true) {
                s.getOutputStream().write(new byte[100_000]);
                Thread.sleep(pause);
            }
        } catch (IOException | InterruptedException e) {
            // the measurement is over
        }
    }
}
