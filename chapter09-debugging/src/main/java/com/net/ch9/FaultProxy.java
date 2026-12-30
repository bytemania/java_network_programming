package com.net.ch9;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** Passes everything on, but damages the way back in a chosen manner. */
final class FaultProxy implements AutoCloseable {

    enum Fault { NONE, LATE, DRIP, SILENT, CUT, RESET }

    private final ServerSocket listener =
            new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    private final int target;
    private final Fault fault;

    FaultProxy(int target, Fault fault) throws IOException {
        this.target = target;
        this.fault = fault;
        Thread.ofVirtual().start(this::accept);
    }

    int port() {
        return listener.getLocalPort();
    }

    private void accept() {
        try {
            while (true) {
                connect(listener.accept());
            }
        } catch (IOException e) {
            // closed
        }
    }

    /** Joins the client to the server; without a server, the client is closed at once. */
    private void connect(Socket client) throws IOException {
        Socket server;
        try {
            server = new Socket(InetAddress.getLoopbackAddress(), target);
        } catch (IOException e) {
            client.close();                      // and go on accepting
            return;
        }
        Thread.ofVirtual().start(() -> copy(client, server, Fault.NONE));
        Thread.ofVirtual().start(() -> copy(server, client, fault));
    }

    /** Copies byte by byte; the fault decides what happens to each one. */
    private static void copy(Socket from, Socket to, Fault fault) {
        try (from; to) {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            int count = 0;
            for (int b; (b = in.read()) >= 0; count++) {
                switch (fault) {
                    case NONE -> { }
                    case LATE -> Thread.sleep(count == 0 ? 500 : 0);
                    case DRIP -> Thread.sleep(200);
                    case SILENT -> {
                        continue;                // the byte disappears
                    }
                    case CUT, RESET -> {
                        if (count == 10) {
                            to.setSoLinger(fault == Fault.RESET, 0);
                            return;              // closes both sides
                        }
                    }
                }
                out.write(b);
            }
        } catch (IOException | InterruptedException e) {
            // one side has gone
        }
    }

    @Override
    public void close() throws IOException {
        listener.close();
    }
}
