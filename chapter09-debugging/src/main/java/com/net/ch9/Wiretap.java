package com.net.ch9;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** Stands between client and server, and prints every byte that passes. */
final class Wiretap implements AutoCloseable {

    private final ServerSocket listener =
            new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    private final int target;
    private final PrintStream log;

    Wiretap(int target, PrintStream log) throws IOException {
        this.target = target;
        this.log = log;
        Thread.ofVirtual().start(this::accept);
    }

    int port() {
        return listener.getLocalPort();
    }

    private void accept() {
        try {
            for (int id = 1; true; id++) {
                Socket client = listener.accept();
                String name = "#" + id;
                Thread.ofVirtual().start(() -> serve(name, client));
            }
        } catch (IOException e) {
            // the wiretap was closed
        }
    }

    private void serve(String name, Socket client) {
        try (client;
             Socket server = new Socket(InetAddress.getLoopbackAddress(), target)) {
            Thread back = Thread.ofVirtual()
                    .start(() -> copy(name + " <--", server, client));
            copy(name + " -->", client, server);
            back.join();                         // then both sockets are closed
        } catch (IOException | InterruptedException e) {
            log.println(name + " " + e.getMessage());
        }
    }

    private void copy(String name, Socket from, Socket to) {
        byte[] buffer = new byte[8 * 1024];
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            for (int n; (n = in.read(buffer)) > 0; ) {
                log.print(name + " " + n + " bytes\n" + HexDump.of(buffer, n));
                out.write(buffer, 0, n);
            }
            log.println(name + " end");
            to.shutdownOutput();                 // pass the end on as well
        } catch (IOException e) {
            log.println(name + " " + e.getMessage());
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

    @Override
    public void close() throws IOException {
        listener.close();
    }
}
