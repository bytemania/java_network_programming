package com.net.appb;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.channels.SocketChannel;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Connects a client while the program has no free file descriptor, so that accept fails. Using
 * them all up starves other programs too, so this runs in a JVM of its own with a low limit.
 */
final class NoDescriptors {

    private NoDescriptors() {
    }

    /** Runs the main method of the class in a JVM that may have only 256 descriptors. */
    static void inAChild(Class<?> main, String server) throws Exception {
        Process child = new ProcessBuilder("/bin/sh", "-c", "ulimit -n 256 && exec \"$0\" \"$@\"",
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-XX:-MaxFDLimit", "-cp", System.getProperty("java.class.path"),
                main.getName(), server).redirectErrorStream(true).start();
        try {
            String output = new String(child.getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8);
            assertThat(child.waitFor()).as(output).isZero();
        } finally {
            child.destroyForcibly();
        }
    }

    /**
     * Connects and waits half a second with every descriptor taken, then frees them. The
     * server must not spin in that time; the caller checks that it still serves clients.
     */
    static void connectWithNone(SocketChannel client, SocketAddress server) throws Exception {
        cpuOfOtherThreads();                         // loads its library while it can
        List<InputStream> taken = new ArrayList<>();
        long busy;
        try {
            try {
                while (true) {
                    taken.add(new FileInputStream("/dev/null"));
                }
            } catch (IOException full) {
                // the limit is reached
            }
            client.connect(server);                  // the kernel accepts, the server cannot
            long before = cpuOfOtherThreads();
            Thread.sleep(500);
            busy = cpuOfOtherThreads() - before;
        } finally {
            for (InputStream in : taken) {
                in.close();
            }
        }
        assertThat(busy / 1_000_000).as("CPU ms of a server that cannot accept").isLessThan(200);
    }

    private static long cpuOfOtherThreads() {
        var threads = ManagementFactory.getThreadMXBean();
        long sum = 0;
        for (long id : threads.getAllThreadIds()) {
            if (id != Thread.currentThread().threadId()) {
                sum += Math.max(0, threads.getThreadCpuTime(id));
            }
        }
        return sum;
    }
}
