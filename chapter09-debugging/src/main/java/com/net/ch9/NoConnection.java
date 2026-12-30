package com.net.ch9;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

/** Five ways to fail before there is a connection. */
public class NoConnection {

    interface Call {
        void run() throws IOException;
    }

    static void main() throws IOException {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        List<Socket> queued = new ArrayList<>();
        try (ServerSocket busy = new ServerSocket(0, 1, loopback)) {    // never accepts
            ServerSocket closed = new ServerSocket(0, 1, loopback);
            closed.close();

            attempt("unknown name", () -> InetAddress.getByName("server.invalid"));
            attempt("nobody listens", () -> connect(closed.getLocalPort()).close());
            attempt("no answer", () -> {
                while (true) {                       // until the accept queue is full
                    queued.add(connect(busy.getLocalPort()));
                }
            });
            attempt("port in use", () ->
                    new ServerSocket(busy.getLocalPort(), 1, loopback).close());
            attempt("not our address", () ->
                    new ServerSocket(0, 1, InetAddress.ofLiteral("192.0.2.1")).close());
        } finally {
            for (Socket socket : queued) {
                socket.close();
            }
        }
    }

    /** Connects to a port on the loopback and waits at most one second. */
    static Socket connect(int port) throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), port), 1_000);
            return socket;
        } catch (IOException e) {
            socket.close();
            throw e;
        }
    }

    static void attempt(String name, Call call) {
        long start = System.nanoTime();
        try {
            call.run();
            IO.println(name + ": no exception");
        } catch (IOException e) {
            IO.println("%s, after %d ms%n    %s: %s".formatted(name,
                    (System.nanoTime() - start) / 1_000_000,
                    e.getClass().getSimpleName(), e.getMessage()));
        }
    }
}
