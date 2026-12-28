package com.net.ch7;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.StandardSocketOptions;
import java.util.concurrent.atomic.AtomicIntegerArray;

/** Four listeners on one port: which of them gets the connections? */
final class ReusePort {

    /** Argument: the number of connections to open. */
    static void main(String[] args) throws Exception {
        int connections = args.length > 0 ? Integer.parseInt(args[0]) : 1_000;
        InetAddress loopback = InetAddress.getLoopbackAddress();
        AtomicIntegerArray accepted = new AtomicIntegerArray(4);
        int port = 0;                            // the first listener chooses it
        for (int i = 0; i < 4; i++) {
            ServerSocket listener = new ServerSocket();
            listener.setOption(StandardSocketOptions.SO_REUSEPORT, true);
            listener.bind(new InetSocketAddress(loopback, port), 128);
            port = listener.getLocalPort();
            int number = i;
            Thread.ofPlatform().daemon().start(() -> {
                try {
                    while (true) {
                        Socket client = listener.accept();
                        accepted.incrementAndGet(number);     // counted before the
                        client.close();                       // client sees the end
                    }
                } catch (Exception e) {
                    IO.println(e);
                }
            });
        }
        for (int i = 0; i < connections; i++) {
            try (Socket s = new Socket(loopback, port)) {
                s.getInputStream().read();       // the server closes first
            }
        }
        IO.println(System.getProperty("os.name") + ", " + connections
                + " connections: " + accepted);
    }
}
