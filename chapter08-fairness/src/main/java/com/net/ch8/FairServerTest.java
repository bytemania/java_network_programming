package com.net.ch8;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicLong;

/** One client with 20 busy connections against five clients with one each. */
final class FairServerTest {

    static final int SECONDS = 5;

    static void main() throws Exception {
        IO.println("                 greedy client  polite client  its wait");
        for (FairServer.Lines lines : FairServer.Lines.values()) {
            int port = new FairServer(lines).listener.getLocalPort();
            AtomicLong greedy = new AtomicLong(), polite = new AtomicLong();
            for (int i = 0; i < 20; i++) {
                Thread.ofVirtual().start(() -> client(port, "greedy", 10, greedy));
            }
            for (int i = 0; i < 5; i++) {
                String name = "polite " + i;
                Thread.ofVirtual().start(() -> client(port, name, 1, polite));
            }
            Thread.sleep(1_000);                   // warm up
            long g = greedy.get(), p = polite.get();
            Thread.sleep(SECONDS * 1_000);
            double greedyRate = (greedy.get() - g) / (double) SECONDS;
            double politeRate = (polite.get() - p) / 5.0 / SECONDS;
            IO.println("%-15s %8.0f/s %13.0f/s %7.0f ms".formatted(
                    lines, greedyRate, politeRate, 1_000 / politeRate));
        }
    }

    /** Keeps a number of requests open: each answer is followed by a new one. */
    static void client(int port, String name, int open, AtomicLong answers) {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            s.setTcpNoDelay(true);
            DataInputStream in = new DataInputStream(s.getInputStream());
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            out.writeUTF(name);
            for (int i = 0; i < open; i++) {
                out.writeLong(i);
            }
            while (true) {
                out.writeLong(in.readLong());
                answers.incrementAndGet();
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
