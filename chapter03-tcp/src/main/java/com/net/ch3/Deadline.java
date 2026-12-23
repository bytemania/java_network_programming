package com.net.ch3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;

/** A per-read timeout does not stop a slow sender; a message deadline does. */
public class Deadline {

    static final int MESSAGE = 10;                 // bytes the client expects
    static final int INTERVAL = 400;               // ms between the server's bytes

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback)) {
            Thread.ofVirtual().start(() -> drip(listener, INTERVAL));
            InetSocketAddress at = new InetSocketAddress(loopback,
                    listener.getLocalPort());

            try (Socket s = new Socket()) {
                s.connect(at, 2_000);
                s.setSoTimeout(1_000);                     // one second per read
                long start = System.nanoTime();
                byte[] m = s.getInputStream().readNBytes(MESSAGE);
                IO.println("read timeout 1 s:  got %d bytes after %.1f s"
                        .formatted(m.length, (System.nanoTime() - start) / 1e9));
            }

            try (Socket s = new Socket()) {
                s.connect(at, 2_000);
                long start = System.nanoTime();
                try {
                    readWithDeadline(s, MESSAGE, 2_000);
                } catch (SocketTimeoutException e) {
                    IO.println("deadline 2 s:      %s: %s after %.1f s".formatted(
                            e.getClass().getSimpleName(), e.getMessage(),
                            (System.nanoTime() - start) / 1e9));
                }
            }
        }
    }

    /** Reads n bytes, failing when the whole message takes more than the budget. */
    static byte[] readWithDeadline(Socket s, int n, long budgetMillis)
            throws IOException {
        long deadline = System.nanoTime() + budgetMillis * 1_000_000;
        InputStream in = s.getInputStream();
        byte[] buffer = new byte[n];
        int done = 0;
        while (done < n) {
            long left = (deadline - System.nanoTime()) / 1_000_000;
            if (left <= 0) {
                throw new SocketTimeoutException("deadline passed, " + done + " of "
                        + n + " bytes");
            }
            s.setSoTimeout((int) left);                    // what is left, not more
            int r = in.read(buffer, done, n - done);
            if (r < 0) {
                throw new IOException("end of stream after " + done + " bytes");
            }
            done += r;
        }
        return buffer;
    }

    /** A server that sends one byte per interval: each read waits less than 1 s. */
    static void drip(ServerSocket listener, int intervalMillis) {
        while (true) {
            try (Socket c = listener.accept()) {
                OutputStream out = c.getOutputStream();
                for (int i = 0; i < MESSAGE; i++) {
                    Thread.sleep(intervalMillis);
                    out.write('x');
                }
            } catch (IOException | InterruptedException e) {
                if (listener.isClosed()) {
                    return;
                }
            }
        }
    }
}
