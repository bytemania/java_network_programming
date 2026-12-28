package com.net.ch7;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** 30 clients, 3 servers, one of them slow. Then one server is stopped. */
final class BalancerDemo {

    static void main() throws Exception {
        for (boolean least : new boolean[] {false, true}) {
            BlockingEcho a = server(2), b = server(2), slow = server(20);
            List<Balancer.Backend> backends = List.of(
                    new Balancer.Backend(a.listener.getLocalPort()),
                    new Balancer.Backend(b.listener.getLocalPort()),
                    new Balancer.Backend(slow.listener.getLocalPort()));
            Balancer balancer = new Balancer(least, backends);
            IO.println(least ? "least connections" : "taking turns");
            run("all three run", balancer, backends);
            b.listener.close();                  // the second server stops
            run("server 2 is gone", balancer, backends);
        }
    }

    static BlockingEcho server(int millis) throws IOException {
        return new BlockingEcho(Thread.ofVirtual().factory(),
                () -> OpenOrClosed.sleep(millis));
    }

    static void run(String name, Balancer balancer, List<Balancer.Backend> backends) {
        backends.forEach(b -> b.total = 0);
        AtomicInteger failed = new AtomicInteger();
        long start = System.nanoTime();
        try (ExecutorService clients = Executors.newFixedThreadPool(30)) {
            for (int i = 0; i < 300; i++) {
                clients.execute(() -> session(balancer, failed));
            }
        }
        IO.println("  %-17s %4d ms, connections %3d %3d %3d, failed %d".formatted(
                name, (System.nanoTime() - start) / 1_000_000, backends.get(0).total,
                backends.get(1).total, backends.get(2).total, failed.get()));
    }

    /** One connection with ten messages. */
    static void session(Balancer balancer, AtomicInteger failed) {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(),
                balancer.listener.getLocalPort())) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            for (int i = 0; i < 10; i++) {
                s.getOutputStream().write(new byte[8]);
                in.readLong();
            }
        } catch (IOException e) {
            failed.incrementAndGet();
        }
    }
}
