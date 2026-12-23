package com.net.ch3;

import com.sun.management.UnixOperatingSystemMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Every socket is a file descriptor: count them, leak them, run out of them. */
public class FileDescriptors {

    static final UnixOperatingSystemMXBean OS = (UnixOperatingSystemMXBean)
            ManagementFactory.getOperatingSystemMXBean();

    /** Stops the leak here unless the descriptor limit stops it first. */
    static final int DEFAULT_MAX = 1_000;

    static void main(String[] args) throws IOException {
        int max = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_MAX;
        IO.println("limit " + OS.getMaxFileDescriptorCount()
                + ", open at start " + OS.getOpenFileDescriptorCount());
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 200, loopback)) {
            IO.println("after the ServerSocket   " + count());
            InetSocketAddress at = new InetSocketAddress(loopback,
                    listener.getLocalPort());

            List<Socket> leaked = leak(listener, at, max, IO::println);  // never closed
            for (Socket s : leaked) {
                s.close();
            }
            IO.println("after closing them all   " + count());
        }
    }

    /**
     * Opens connections without closing them, two descriptors each, until one fails
     * or the maximum is reached. Both ends of every connection are returned.
     */
    static List<Socket> leak(ServerSocket listener, InetSocketAddress at, int max,
            Consumer<String> log) {
        List<Socket> leaked = new ArrayList<>();
        try {
            while (leaked.size() / 2 < max) {
                Socket client = new Socket();
                client.connect(at, 2_000);
                leaked.add(client);
                leaked.add(listener.accept());             // two descriptors each
                if (leaked.size() % 100 == 0) {
                    log.accept("after %3d connections   %s"
                            .formatted(leaked.size() / 2, count()));
                }
            }
            log.accept("stopped at the maximum of %d connections".formatted(max));
        } catch (IOException e) {
            log.accept("after %3d connections   %s".formatted(leaked.size() / 2, e));
        }
        return leaked;
    }

    static long open() {
        return OS.getOpenFileDescriptorCount();
    }

    static String count() {
        return open() + " open";
    }
}
