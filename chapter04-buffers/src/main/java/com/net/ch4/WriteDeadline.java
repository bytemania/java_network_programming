package com.net.ch4;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** A deadline for a whole write, against a peer that never reads. */
public class WriteDeadline {

    static final ScheduledExecutorService WATCHDOG =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "watchdog");
                t.setDaemon(true);
                return t;
            });

    /** Usage: WriteDeadline [deadline-seconds]; the default is 2. */
    static void main(String[] args) throws Exception {
        Duration deadline = Duration.ofSeconds(args.length > 0 ? Long.parseLong(args[0]) : 2);
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback);
                Socket attacker = new Socket(loopback, listener.getLocalPort());
                Socket server = listener.accept()) {
            IO.println("a client on port " + attacker.getLocalPort()
                    + " asks for 64 MiB and never reads");
            byte[] response = new byte[64 * 1024 * 1024];
            long start = System.nanoTime();
            try {
                long sent = writeWithDeadline(server, response, deadline);
                IO.println("sent " + sent + " bytes");
            } catch (IOException e) {
                IO.println("after %.1f s: %s".formatted(
                        (System.nanoTime() - start) / 1e9, e.getMessage()));
            }
            IO.println("server socket closed: " + server.isClosed());
        }
    }

    /** Writes in 64 KiB pieces; closes the socket if the whole write is late. */
    static long writeWithDeadline(Socket s, byte[] data, Duration deadline)
            throws IOException {
        long[] sent = {0};
        ScheduledFuture<?> alarm = WATCHDOG.schedule(() -> {
            try {
                s.close();                        // wakes the blocked write
            } catch (IOException e) {
                // already closed
            }
        }, deadline.toMillis(), TimeUnit.MILLISECONDS);
        try {
            OutputStream out = s.getOutputStream();
            for (int off = 0; off < data.length; off += 64 * 1024) {
                int n = Math.min(64 * 1024, data.length - off);
                out.write(data, off, n);
                sent[0] += n;
            }
            return sent[0];
        } catch (IOException e) {
            if (s.isClosed()) {
                throw new IOException("write deadline of " + show(deadline)
                        + " passed after " + sent[0] + " bytes: "
                        + e.getMessage(), e);
            }
            throw e;
        } finally {
            alarm.cancel(false);
        }
    }

    /** Whole seconds as "2 s", anything else as "300 ms". */
    static String show(Duration d) {
        return d.toMillis() % 1000 == 0 ? d.toSeconds() + " s" : d.toMillis() + " ms";
    }
}
