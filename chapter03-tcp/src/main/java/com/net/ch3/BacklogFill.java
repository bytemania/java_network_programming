package com.net.ch3;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

/** Fills the accept queue of a server that never calls accept. */
public class BacklogFill {

    /** How many connects completed and how the next one ended. */
    record Fill(List<Socket> clients, String outcome) {
        int completed() {
            return clients.size();
        }
    }

    static void main() throws IOException {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        for (int backlog : new int[] {1, 4, 16}) {
            try (ServerSocket listener = new ServerSocket(0, backlog, loopback)) {
                InetSocketAddress at = new InetSocketAddress(loopback,
                        listener.getLocalPort());
                Fill fill = fill(at, 500);
                IO.println("backlog %2d: %2d connections completed, then %s"
                        .formatted(backlog, fill.completed(), fill.outcome()));

                listener.accept().close();                  // make room for one
                try (Socket s = new Socket()) {
                    s.connect(at, 500);
                    IO.println("            after one accept: connect ok");
                } catch (IOException e) {
                    IO.println("            after one accept: " + e);
                }
                for (Socket s : fill.clients()) {
                    s.close();
                }
            }
        }
    }

    /** Connects until one attempt fails (or 100 succeed); the server never accepts. */
    static Fill fill(InetSocketAddress at, int timeoutMillis) throws IOException {
        List<Socket> clients = new ArrayList<>();
        String outcome = "";
        while (clients.size() < 100) {
            Socket s = new Socket();
            long start = System.nanoTime();
            try {
                s.connect(at, timeoutMillis);
                clients.add(s);
            } catch (IOException e) {
                outcome = "%s after %d ms".formatted(e.getClass().getSimpleName(),
                        (System.nanoTime() - start) / 1_000_000);
                s.close();
                break;
            }
        }
        return new Fill(clients, outcome);
    }
}
