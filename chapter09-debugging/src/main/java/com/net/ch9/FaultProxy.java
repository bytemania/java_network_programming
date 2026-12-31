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
                Socket client = listener.accept();
                Thread.ofVirtual().start(() -> serve(client));
            }
        } catch (IOException e) {
            // closed
        }
    }

    /** Joins the client to the server; without a server, the client is closed at once. */
    private void serve(Socket client) {
        try (client;
             Socket server = new Socket(InetAddress.getLoopbackAddress(), target)) {
            Thread back = Thread.ofVirtual().start(() -> copy(server, client, fault));
            copy(client, server, Fault.NONE);
            back.join();                         // then both sockets are closed
        } catch (IOException | InterruptedException e) {
            // the server cannot be reached
        }
    }

    /** Copies byte by byte; the fault decides what happens to each one. */
    private static void copy(Socket from, Socket to, Fault fault) {
        try {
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
                            throw new IOException("broken on purpose");
                        }
                    }
                }
                out.write(b);
            }
            to.shutdownOutput();                 // pass the end on
        } catch (IOException | InterruptedException e) {
            close(to);
            close(from);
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
