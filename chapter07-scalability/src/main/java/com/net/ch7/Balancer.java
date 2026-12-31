package com.net.ch7;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Comparator;
import java.util.List;

/** Shares connections among several servers. It copies bytes and reads nothing. */
final class Balancer {

    static final class Backend {
        final int port;
        int open, total;                         // guarded by the balancer
        long downUntil = System.nanoTime();      // left out until then

        Backend(int port) {
            this.port = port;
        }
    }

    final ServerSocket listener =
            new ServerSocket(0, 128, InetAddress.getLoopbackAddress());
    private final List<Backend> backends;
    private final boolean leastConnections;
    private int next;

    Balancer(boolean leastConnections, List<Backend> backends) throws IOException {
        this.leastConnections = leastConnections;
        this.backends = backends;
        Thread.ofPlatform().daemon().start(this::accept);
    }

    private void accept() {
        try {
            while (true) {
                Socket client = listener.accept();
                Thread.ofVirtual().start(() -> serve(client));
            }
        } catch (IOException e) {
            // the listener was closed
        }
    }

    private void serve(Socket client) {
        try (client) {
            Backend b;
            while ((b = choose()) != null) {     // null: no server is left
                try (Socket server = connect(b)) {
                    if (server != null) {
                        Thread.ofVirtual().start(() -> copy(client, server));
                        copy(server, client);
                        return;
                    }
                } finally {
                    release(b);
                }
            }
        } catch (IOException e) {
            // one of the two sides has gone
        }
    }

    private synchronized Backend choose() {
        long now = System.nanoTime();
        List<Backend> up =
                backends.stream().filter(b -> now - b.downUntil >= 0).toList();
        if (up.isEmpty()) {
            return null;
        }
        Backend b = leastConnections
                ? up.stream().min(Comparator.comparingInt(x -> x.open)).get()
                : up.get(Math.floorMod(next++, up.size()));
        b.open++;
        return b;
    }

    /** Connects, or returns null and leaves this server out for one second. */
    private Socket connect(Backend b) {
        try {
            Socket s = new Socket();
            s.connect(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), b.port), 1_000);
            synchronized (this) {
                b.total++;
            }
            return s;
        } catch (IOException e) {
            synchronized (this) {
                b.downUntil = System.nanoTime() + 1_000_000_000L;
            }
            return null;
        }
    }

    private synchronized void release(Backend b) {
        b.open--;
    }

    private static void copy(Socket from, Socket to) {
        try {
            from.getInputStream().transferTo(to.getOutputStream());
            to.shutdownOutput();                 // passes the end on
        } catch (IOException e) {                // one side broke: end both
            close(from);
            close(to);
        }
    }

    private static void close(Socket s) {
        try {
            s.close();
        } catch (IOException e) {
            // it is gone either way
        }
    }
}
