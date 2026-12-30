package com.net.ch9;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** Five ways in which an open connection stops working. */
public class LostConnection {

    interface Story {
        String tell(Socket client, Socket server) throws Exception;
    }

    static void main() throws Exception {
        play("silence", (client, server) -> {
            client.setSoTimeout(500);
            return "read " + client.getInputStream().read();
        });
        play("peer closed", (client, server) -> {
            server.close();
            return "read " + client.getInputStream().read();
        });
        play("peer reset", (client, server) -> {
            server.setSoLinger(true, 0);         // close sends RST instead of FIN
            server.close();
            return "read " + client.getInputStream().read();
        });
        play("writing too late", (client, server) -> {
            server.close();
            client.getOutputStream().write(1);   // looks fine, but is answered by RST
            Thread.sleep(100);
            client.getOutputStream().write(2);
            return "wrote two bytes";
        });
        play("we closed it", (client, server) -> {
            Thread.ofVirtual().start(() -> {
                try {
                    Thread.sleep(100);
                    client.close();
                } catch (IOException | InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            });
            return "read " + client.getInputStream().read();
        });
    }

    /** Tells one story with both ends of a fresh connection, and prints how it ends. */
    static void play(String name, Story story) throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 1, loopback);
             Socket client = new Socket(loopback, listener.getLocalPort());
             Socket server = listener.accept()) {
            String result;
            try {
                result = story.tell(client, server);
            } catch (IOException e) {
                result = e.getClass().getSimpleName() + ": " + e.getMessage();
            }
            IO.println("%-17s %s".formatted(name, result));
        }
    }
}
