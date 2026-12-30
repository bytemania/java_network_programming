package com.net.ch9;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Three sick connections, and what netstat shows of them (macOS). */
public class KernelView {

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 5, loopback)) {
            int port = listener.getLocalPort();
            IO.println("the server has port " + port);

            Socket a = new Socket(loopback, port);
            Socket forgotten = listener.accept();
            a.close();                           // the server never closes its side
            show("1. the server forgot to close", port, a.getLocalPort());

            Socket b = new Socket(loopback, port);
            Socket lazy = listener.accept();
            b.getOutputStream().write(new byte[1_000]);
            show("2. the server does not read", port, b.getLocalPort());

            Thread.ofPlatform().daemon().start(() -> fill(b));
            show("3. and the client writes on and on", port, b.getLocalPort());

            forgotten.close();
            lazy.close();
            b.close();
        }
    }

    /** Writes until the connection breaks; blocks as soon as all buffers are full. */
    static void fill(Socket s) {
        try {
            while (true) {
                s.getOutputStream().write(new byte[64 * 1024]);
            }
        } catch (IOException e) {
            // the program ends
        }
    }

    /** Prints the two netstat lines of the connection between these two ports. */
    static void show(String title, int port, int peer) throws Exception {
        Thread.sleep(500);
        IO.println(title);
        Process netstat = new ProcessBuilder("netstat", "-an", "-p", "tcp").start();
        try (InputStream in = netstat.getInputStream()) {
            new String(in.readAllBytes(), StandardCharsets.US_ASCII).lines()
                    .filter(l -> l.contains("." + port + " ")
                            && l.contains("." + peer + " "))
                    .forEach(l -> IO.println("   " + l.strip()));
        }
    }
}
