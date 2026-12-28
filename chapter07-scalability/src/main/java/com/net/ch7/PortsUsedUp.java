package com.net.ch7;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** A client with only 100 local ports opens and closes short connections. */
final class PortsUsedUp {

    static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();
    static final int FIRST = 40_000, PORTS = 100;

    static void main() throws Exception {
        int a = server(), b = server();
        IO.println("server A:             " + connectFromEachPort(a));
        IO.println("server A again:       " + connectFromEachPort(a));
        IO.println("server B, same ports: " + connectFromEachPort(b));
        long start = System.nanoTime();
        String result;
        do {
            Thread.sleep(1_000);
            result = connectFromEachPort(a);
        } while (result.startsWith("0"));
        IO.println("server A after %d s:  %s".formatted(
                (System.nanoTime() - start) / 1_000_000_000, result));
    }

    /** Opens and closes one short connection from each of the 100 local ports. */
    static String connectFromEachPort(int serverPort) {
        int connected = 0;
        String failure = "";
        for (int i = 0; i < PORTS; i++) {
            try (Socket s = new Socket()) {
                s.setReuseAddress(true);         // helps bind, but not connect
                s.bind(new InetSocketAddress(LOOPBACK, FIRST + i));
                s.connect(new InetSocketAddress(LOOPBACK, serverPort), 1_000);
                s.shutdownOutput();              // the client closes first
                s.getInputStream().read();       // until the server closes too
                connected++;
            } catch (IOException e) {
                failure = ", " + e.getMessage();
            }
        }
        return connected + " connected" + failure;
    }

    /** Accepts connections, waits for the client's end, and closes. */
    static int server() throws IOException {
        ServerSocket listener = new ServerSocket(0, 128, LOOPBACK);
        Thread.ofPlatform().daemon().start(() -> {
            while (true) {
                try (Socket s = listener.accept()) {
                    s.getInputStream().read();
                } catch (IOException e) {
                    IO.println("server: " + e);
                }
            }
        });
        return listener.getLocalPort();
    }
}
