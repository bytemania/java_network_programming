package com.net.appd;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** A price server that is quick, but every 300th answer takes three seconds. */
public class SlowPrices {

    static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 7100;
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(port, 5, loopback)) {
            while (true) {
                try (Socket s = listener.accept()) {
                    answer(s);
                } catch (IOException e) {
                    IO.println("the shop has gone");
                }
            }
        }
    }

    static void answer(Socket s) throws IOException, InterruptedException {
        for (int i = 1; s.getInputStream().read() != -1; i++) {
            if (i % 300 == 0) {
                Thread.sleep(3_000);
            }
            s.getOutputStream().write(42);
        }
    }
}
