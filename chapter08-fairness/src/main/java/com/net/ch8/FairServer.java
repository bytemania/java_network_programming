package com.net.ch8;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/** Four workers answer all requests. Who has to wait behind whom? */
final class FairServer {

    enum Lines { ONE_FOR_ALL, PER_CONNECTION, PER_CLIENT }

    final ServerSocket listener =
            new ServerSocket(0, 128, InetAddress.getLoopbackAddress());
    private final FairQueue<Runnable> queue = new FairQueue<>(1_000);
    private final Lines lines;

    FairServer(Lines lines) throws IOException {
        this.lines = lines;
        for (int i = 0; i < 4; i++) {
            Thread.ofPlatform().daemon().start(this::work);
        }
        Thread.ofPlatform().daemon().start(this::accept);
    }

    private void accept() {
        try {
            while (true) {
                Socket s = listener.accept();
                Thread.ofVirtual().start(() -> serve(s));
            }
        } catch (IOException e) {
            // the listener was closed
        }
    }

    private void serve(Socket s) {
        BlockingQueue<Long> answers = new ArrayBlockingQueue<>(1_000);
        Thread writer = Thread.ofVirtual().unstarted(() -> write(s, answers));
        try (s) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            String client = in.readUTF();          // a real server checks a login
            String line = switch (lines) {
                case ONE_FOR_ALL -> "all";
                case PER_CONNECTION -> "port " + s.getPort();
                case PER_CLIENT -> client;
            };
            writer.start();
            while (true) {
                long request = in.readLong();
                if (!queue.offer(line, () -> answer(s, answers, request))) {
                    return;                        // far too many: hang up
                }
            }
        } catch (IOException e) {
            // the client has gone
        } finally {
            writer.interrupt();
        }
    }

    private void work() {
        try {
            while (true) {
                queue.take().run();
            }
        } catch (InterruptedException e) {
            // nobody interrupts the workers
        }
    }

    /** Done by a worker: it must never wait for a client. */
    private static void answer(Socket s, BlockingQueue<Long> answers, long request) {
        try {
            Thread.sleep(5);                       // the work
            if (!answers.offer(request)) {
                s.close();                         // it does not read: hang up
            }
        } catch (IOException | InterruptedException e) {
            // the client has gone
        }
    }

    /** One thread for each connection writes. Only this one may have to wait. */
    private static void write(Socket s, BlockingQueue<Long> answers) {
        try {
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            while (true) {
                out.writeLong(answers.take());
            }
        } catch (IOException | InterruptedException e) {
            // the connection is over
        }
    }
}
