package com.net.ch9;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** An echo server that writes one line for each connection, at its end. */
public class ConnectionLog {

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 5, loopback)) {
            Thread.ofVirtual().start(() -> accept(listener));
            Socket polite = new Socket(loopback, listener.getLocalPort());
            polite.getOutputStream().write(new byte[300]);
            polite.getInputStream().readNBytes(300);
            polite.close();
            Socket silent = new Socket(loopback, listener.getLocalPort());
            silent.getOutputStream().write(new byte[5]);
            Socket broken = new Socket(loopback, listener.getLocalPort());
            broken.getOutputStream().write(new byte[20]);
            broken.getInputStream().readNBytes(20);
            broken.setSoLinger(true, 0);
            broken.close();
            Thread.sleep(1_500);
            silent.close();
        }
    }

    static void accept(ServerSocket listener) {
        try {
            for (int id = 1; true; id++) {
                Socket s = listener.accept();
                int number = id;
                Thread.ofVirtual().start(() -> serve(number, s));
            }
        } catch (IOException e) {
            // the server stops
        }
    }

    /** Echoes until the connection ends, and then tells its story in one line. */
    static void serve(int id, Socket s) {
        long start = System.nanoTime(), in = 0, out = 0;
        String end = "closed by client";
        try (s) {
            s.setSoTimeout(1_000);
            byte[] buffer = new byte[1_024];
            for (int n; (n = s.getInputStream().read(buffer)) > 0; ) {
                in += n;
                s.getOutputStream().write(buffer, 0, n);
                out += n;
            }
        } catch (IOException e) {
            end = e.getMessage();
        }
        IO.println("conn=%d peer=%s:%d ms=%d in=%d out=%d end=\"%s\"".formatted(id,
                s.getInetAddress().getHostAddress(), s.getPort(),
                (System.nanoTime() - start) / 1_000_000, in, out, end));
    }
}
