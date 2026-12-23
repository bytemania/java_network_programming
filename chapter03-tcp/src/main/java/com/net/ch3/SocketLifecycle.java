package com.net.ch3;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** The states of a java.net.Socket, from creation to close, and two surprises. */
public class SocketLifecycle {

    static void main() throws IOException {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket()) {
            IO.println("%-20s %-6s %-10s %-7s %-8s %-9s %s".formatted("", "bound",
                    "connected", "closed", "in shut", "out shut", "local port"));
            show("server created", listener);
            listener.bind(new InetSocketAddress(loopback, 0), 50);
            show("server bound", listener);
            InetSocketAddress at = new InetSocketAddress(loopback,
                    listener.getLocalPort());

            Socket s = new Socket();
            show("created", s);
            s.connect(at, 2_000);
            Socket peer = listener.accept();
            show("connected", s);
            s.shutdownOutput();
            show("output shut down", s);
            s.close();
            show("closed", s);
            try {
                s.getInputStream();
            } catch (IOException e) {
                IO.println("  getInputStream after close: " + e.getMessage());
            }
            peer.close();

            // Closing one of the streams closes the whole socket
            Socket t = new Socket();
            t.connect(at, 2_000);
            Socket peer2 = listener.accept();
            t.getInputStream().close();
            show("input stream closed", t);
            peer2.close();
        }
    }

    static void show(String step, Socket s) {
        IO.println(row(step, s));
    }

    static void show(String step, ServerSocket s) {
        IO.println(row(step, s));
    }

    static String row(String step, Socket s) {
        return "%-20s %-6s %-10s %-7s %-8s %-9s %d".formatted(step, s.isBound(),
                s.isConnected(), s.isClosed(), s.isInputShutdown(),
                s.isOutputShutdown(), s.getLocalPort());
    }

    static String row(String step, ServerSocket s) {
        return "%-20s %-6s %-10s %-7s %-8s %-9s %d".formatted(step, s.isBound(),
                "", s.isClosed(), "", "", s.getLocalPort());
    }
}
