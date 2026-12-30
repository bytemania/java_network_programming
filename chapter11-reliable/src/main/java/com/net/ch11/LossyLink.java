package com.net.ch11;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.function.Supplier;

/** Stands between client and desk, and loses the request or the answer. */
class LossyLink implements AutoCloseable {

    enum Loss { NONE, REQUEST, ANSWER }

    private final ServerSocket listener =
            new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    private final int target;
    private final Supplier<Loss> next;

    LossyLink(int target, Supplier<Loss> next) throws IOException {
        this.target = target;
        this.next = next;
        Thread.ofVirtual().start(this::accept);
    }

    int port() {
        return listener.getLocalPort();
    }

    private void accept() {
        try {
            while (true) {
                Socket client = listener.accept();
                Loss loss = next.get();
                Thread.ofVirtual().start(() -> pass(client, loss));
            }
        } catch (IOException e) {
            // closed
        }
    }

    /** Passes one request on and its answer back, or loses one of the two. */
    private void pass(Socket client, Loss loss) {
        try (client) {
            byte[] request = client.getInputStream().readNBytes(12);
            if (loss == Loss.REQUEST) {
                return;                                  // the desk sees nothing
            }
            try (Socket desk = new Socket(InetAddress.getLoopbackAddress(), target)) {
                desk.getOutputStream().write(request);
                byte[] answer = desk.getInputStream().readNBytes(8);
                if (loss == Loss.NONE) {
                    client.getOutputStream().write(answer);
                }
            }
        } catch (IOException e) {
            // one side has gone
        }
    }

    @Override
    public void close() throws IOException {
        listener.close();
    }
}
