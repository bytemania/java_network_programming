package com.net.appd;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** Three reads of 1.5 seconds each. Only the first one gets an answer. */
public class ThreeReads {

    static final int WAIT = 1_500;

    static void main(String[] args) throws Exception {
        try (ServerSocket server = new ServerSocket(0, 5,
                InetAddress.getLoopbackAddress())) {
            for (String end : new String[] {"answer", "timeout", "close"}) {
                Thread.ofPlatform().name(end).start(() -> read(server, end)).join();
            }
        }
    }

    static void read(ServerSocket server, String end) {
        try (Socket s = new Socket(server.getInetAddress(), server.getLocalPort());
                Socket other = server.accept()) {
            if (end.equals("timeout")) {
                s.setSoTimeout(WAIT);
            } else {
                Thread.ofPlatform().start(() -> finish(end, s, other));
            }
            s.getInputStream().read();
            IO.println(end + ": the read is over");
        } catch (IOException e) {
            IO.println(end + ": " + e);
        }
    }

    static void finish(String end, Socket s, Socket other) {
        try {
            Thread.sleep(WAIT);
            if (end.equals("answer")) {
                other.getOutputStream().write(1);
            } else {
                s.close();                           // while the other thread reads
            }
        } catch (IOException | InterruptedException e) {
            // the program ends
        }
    }
}
