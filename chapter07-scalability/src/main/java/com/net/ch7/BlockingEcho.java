package com.net.ch7;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicReference;

/** Sends back messages of 8 bytes, with one thread for each connection. */
final class BlockingEcho {

    final ServerSocket listener =
            new ServerSocket(0, 128, InetAddress.getLoopbackAddress());
    private final ThreadFactory threads;         // makes platform or virtual threads
    private final Runnable work;                 // done once for every message

    BlockingEcho(ThreadFactory threads, Runnable work) throws IOException {
        this.threads = threads;
        this.work = work;
        Thread.ofPlatform().daemon().start(this::accept);
    }

    private void accept() {
        try {
            while (true) {
                Socket s = listener.accept();
                try {
                    threads.newThread(() -> echo(s)).start();
                } catch (OutOfMemoryError e) {   // the system gives no more threads
                    s.close();
                }
            }
        } catch (IOException e) {
            // the listener was closed
        }
    }

    private void echo(Socket s) {
        try (s) {
            s.setTcpNoDelay(true);
            DataInputStream in = new DataInputStream(s.getInputStream());
            byte[] message = new byte[8];
            while (true) {
                in.readFully(message);
                work.run();
                s.getOutputStream().write(message);
            }
        } catch (IOException e) {
            // the client has gone
        }
    }

    /** Runs the server with platform and with virtual threads, and sends five messages to each. */
    static void main() throws Exception {
        for (String kind : new String[] {"platform", "virtual"}) {
            ThreadFactory factory = kind.equals("platform")
                    ? Thread.ofPlatform().daemon().factory() : Thread.ofVirtual().factory();
            AtomicReference<Thread> worker = new AtomicReference<>();
            BlockingEcho server = new BlockingEcho(factory,
                    () -> worker.set(Thread.currentThread()));
            IO.println("%s threads, server on port %d".formatted(kind, server.listener.getLocalPort()));
            try (Socket s = new Socket(InetAddress.getLoopbackAddress(),
                    server.listener.getLocalPort())) {
                DataInputStream in = new DataInputStream(s.getInputStream());
                s.setTcpNoDelay(true);
                for (int i = 1; i <= 5; i++) {
                    long planned = System.nanoTime();     // the message is its own stopwatch
                    s.getOutputStream().write(ByteBuffer.allocate(8).putLong(planned).array());
                    long back = in.readLong();
                    IO.println("  message %d: answered after %d us (echo %s)".formatted(i,
                            (System.nanoTime() - back) / 1_000, back == planned ? "equal" : "WRONG"));
                }
            }
            IO.println("  the connection was served by a %s thread".formatted(
                    worker.get().isVirtual() ? "virtual" : "platform"));
            server.listener.close();
        }
    }
}
