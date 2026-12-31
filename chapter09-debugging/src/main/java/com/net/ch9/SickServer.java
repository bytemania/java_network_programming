package com.net.ch9;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** Answers each byte with the same byte. Has four workers, and a mistake. */
final class SickServer implements AutoCloseable {

    final ServerSocket listener =
            new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    private final int timeout;

    SickServer(int timeout) throws IOException {
        this.timeout = timeout;
        for (int i = 1; i <= 4; i++) {
            Thread.ofPlatform().daemon().name("worker-" + i).start(this::work);
        }
    }

    private void work() {
        while (!listener.isClosed()) {
            try (Socket s = listener.accept()) {
                s.setSoTimeout(timeout);         // 0 means: wait for ever
                for (int b; (b = s.getInputStream().read()) >= 0; ) {
                    s.getOutputStream().write(b);
                }
            } catch (IOException e) {
                // this client is lost, the next one please
            }
        }
    }

    @Override
    public void close() throws IOException {
        listener.close();
    }
}
