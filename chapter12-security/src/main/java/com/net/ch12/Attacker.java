package com.net.ch12;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;

/** Sits on the wire. A rule decides what happens to each frame. */
final class Attacker implements AutoCloseable {

    interface Rule {
        /** Returns the frames to send on, or null to cut the connection. */
        List<byte[]> pass(boolean toServer, int number, byte[] frame);
    }

    final ServerSocket listener =
            new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    private final int target;
    private final Rule rule;

    Attacker(int target, Rule rule) throws IOException {
        this.target = target;
        this.rule = rule;
        Thread.ofVirtual().start(this::accept);
    }

    /** Each client gets its own connection to the target, and a thread per direction. */
    private void accept() {
        try {
            while (true) {
                Socket client = listener.accept();
                Socket server = new Socket(InetAddress.getLoopbackAddress(), target);
                Thread.ofVirtual().start(() -> pump(client, server, true));
                Thread.ofVirtual().start(() -> pump(server, client, false));
            }
        } catch (IOException e) {
            // closed
        }
    }

    /** Frames of one direction, numbered from 1, through the rule. */
    private void pump(Socket from, Socket to, boolean toServer) {
        try (from; to) {
            DataInputStream in = new DataInputStream(from.getInputStream());
            for (int number = 1; true; number++) {
                List<byte[]> next = rule.pass(toServer, number, Frames.read(in));
                if (next == null) {
                    return;
                }
                for (byte[] frame : next) {
                    to.getOutputStream().write(frame);
                }
            }
        } catch (IOException e) {
            // one side is gone, so the other one goes too
        }
    }

    @Override
    public void close() throws IOException {
        listener.close();
    }
}
