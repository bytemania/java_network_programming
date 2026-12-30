package com.net.ch9;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketAddress;

/** What an exception says by itself, and what it should say. */
public class ErrorText {

    static void main() {
        SocketAddress nobody =
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 1);
        try (Socket s = new Socket()) {
            s.connect(nobody, 1_000);
        } catch (IOException e) {
            IO.println("Java:   " + e.getMessage());
        }
        try (Socket s = connect("order service", nobody, 1_000)) {
            IO.println("connected to " + s.getRemoteSocketAddress());
        } catch (IOException e) {
            IO.println("better: " + e.getMessage());
            IO.println("cause:  " + e.getCause().getMessage());
        }
    }

    /** Like Socket.connect, but the exception says what was tried. */
    static Socket connect(String what, SocketAddress address, int timeout)
            throws IOException {
        long start = System.nanoTime();
        Socket s = new Socket();
        try {
            s.connect(address, timeout);
            return s;
        } catch (IOException e) {
            s.close();
            long ms = (System.nanoTime() - start) / 1_000_000;
            throw new IOException("no connection to the " + what + " at " + address
                    + " after " + ms + " of " + timeout + " ms", e);
        }
    }
}
