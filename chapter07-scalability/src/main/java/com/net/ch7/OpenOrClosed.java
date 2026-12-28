package com.net.ch7;

import java.io.DataInputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** The same server, with one pause of 500 ms, measured in two ways. */
final class OpenOrClosed {

    static void main() throws Exception {
        IO.println("              messages   median      99 %       max");

        List<Double> ms = new ArrayList<>();     // one client that waits
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), server())) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            long end = System.nanoTime() + 3_000_000_000L;
            while (System.nanoTime() < end) {
                long start = System.nanoTime();
                s.getOutputStream().write(new byte[8]);
                in.readLong();
                ms.add((System.nanoTime() - start) / 1e6);
                Thread.sleep(2);
            }
        }
        Collections.sort(ms);
        print("waits", ms.size(), ms.get(ms.size() / 2), ms.get(ms.size() * 99 / 100),
                ms.getLast());

        Load load = new Load(server(), 1, 400, 3);     // one client with a plan
        print("has a plan", 1200, load.percentile(50), load.percentile(99),
                load.percentile(100));
    }

    /** An echo server that stands still for 500 ms at message 400. */
    static int server() throws Exception {
        AtomicInteger count = new AtomicInteger();
        return new BlockingEcho(Thread.ofVirtual().factory(), () -> {
            if (count.incrementAndGet() == 400) {
                sleep(500);
            }
        }).listener.getLocalPort();
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    static void print(String name, int n, double p50, double p99, double max) {
        IO.println("%-12s %9d %5.1f ms %6.1f ms %6.1f ms".formatted(name, n, p50,
                p99, max));
    }
}
