package com.net.ch3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;

/** Measures write-write-read round trips with and without the Nagle algorithm. */
public class NagleDelay {

    static final int ROUNDS = 200;

    /** Round-trip times of one configuration, in microseconds. */
    record Result(boolean noDelay, boolean split, long medianMicros, long p90Micros) {
        @Override
        public String toString() {
            return "TCP_NODELAY=%-5b %-11s median %6.3f ms  p90 %6.3f ms".formatted(
                    noDelay, split ? "two writes" : "one write",
                    medianMicros / 1000.0, p90Micros / 1000.0);
        }
    }

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback)) {
            Thread.ofVirtual().start(() -> answer(listener));
            InetSocketAddress at = new InetSocketAddress(loopback,
                    listener.getLocalPort());
            for (boolean noDelay : new boolean[] {false, true}) {
                for (boolean split : new boolean[] {true, false}) {
                    IO.println(measure(at, noDelay, split, ROUNDS));
                }
            }
        }
    }

    /** Sends a 10-byte header and a 100-byte body, then waits for a 1-byte reply. */
    static Result measure(InetSocketAddress at, boolean noDelay, boolean split,
            int rounds) throws IOException {
        try (Socket s = new Socket()) {
            s.connect(at, 2_000);
            s.setSoTimeout(5_000);
            s.setTcpNoDelay(noDelay);
            OutputStream out = s.getOutputStream();
            InputStream in = s.getInputStream();
            byte[] header = new byte[10], body = new byte[100];
            byte[] whole = new byte[110];
            long[] micros = new long[rounds];
            for (int i = 0; i < rounds; i++) {
                long start = System.nanoTime();
                if (split) {
                    out.write(header);                     // two small writes
                    out.write(body);
                } else {
                    out.write(whole);                      // one write
                }
                if (in.read() < 0) {
                    throw new IOException("server closed");
                }
                micros[i] = (System.nanoTime() - start) / 1_000;
            }
            Arrays.sort(micros);
            return new Result(noDelay, split, micros[rounds / 2], micros[rounds * 9 / 10]);
        }
    }

    /** Reads 110 bytes, then answers with one byte, for every connection. */
    static void answer(ServerSocket listener) {
        while (!listener.isClosed()) {
            try (Socket c = listener.accept()) {
                InputStream in = c.getInputStream();
                OutputStream out = c.getOutputStream();
                while (in.readNBytes(110).length == 110) {
                    out.write(1);
                }
            } catch (IOException e) {
                // the listener was closed
            }
        }
    }
}
