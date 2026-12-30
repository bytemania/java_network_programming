package com.net.ch9;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Semaphore;

/** Three threads that wait, and a dump that tells for what. */
public class WhoWaits {

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        Semaphore pool = new Semaphore(0);                   // no connection is free
        try (ServerSocket listener = new ServerSocket(0, 5, loopback);
             Socket a = new Socket(loopback, listener.getLocalPort());
             Socket b = new Socket(loopback, listener.getLocalPort())) {
            Thread.ofPlatform().daemon().name("order-16").start(() -> read(a));
            Thread.ofVirtual().name("order-17").start(() -> read(b));
            Thread.ofVirtual().name("order-18").start(() -> borrow(pool));
            Thread.sleep(300);

            Path file = Files.createTempDirectory("dump").resolve("threads.txt");
            ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class)
                    .dumpThreads(file.toString(),
                            HotSpotDiagnosticMXBean.ThreadDumpFormat.TEXT_PLAIN);
            for (String thread : Files.readString(file).split("\n\n")) {
                if (thread.contains("\"order-")) {
                    thread.lines().filter(WhoWaits::interesting)
                            .map(line -> line.replace("java.base/", ""))
                            .forEach(IO::println);
                }
            }
        }
    }

    /** Leaves out most lines about the inside of the JDK. */
    static boolean interesting(String line) {
        return line.contains("order-") || line.contains("parking")
                || line.contains("Socket.java") || line.contains("Semaphore.java")
                || line.contains("com.net");
    }

    /** Takes a place from the pool, and waits as long as there is none. */
    static void borrow(Semaphore pool) {
        pool.acquireUninterruptibly();
    }

    /** Waits for one byte from the other side. */
    static void read(Socket s) {
        try {
            s.getInputStream().read();
        } catch (IOException e) {
            // the program ends
        }
    }
}
