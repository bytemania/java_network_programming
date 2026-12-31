package com.net.ch8;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/** Four workers answer all requests. Who has to wait behind whom? */
final class FairServer {

    enum Lines { ONE_FOR_ALL, PER_CONNECTION, PER_CLIENT }

    static final int OPEN = 1_000;                 // requests of one connection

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
        BlockingQueue<Long> answers = new ArrayBlockingQueue<>(OPEN);
        Semaphore free = new Semaphore(OPEN);      // one is taken by each request
        Thread writer = Thread.ofVirtual().unstarted(() -> write(s, answers, free));
        try (s) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            String client = in.readUTF();          // a real server checks a login
            String line = switch (lines) {
                case ONE_FOR_ALL -> "all";
                case PER_CONNECTION -> "port " + s.getPort();
                case PER_CLIENT -> client;
            };
            writer.start();
            read(in, line, answers, free);
            free.tryAcquire(OPEN, 10, TimeUnit.SECONDS);     // the last answers
        } catch (IOException | InterruptedException e) {
            // the client has gone, or it sent far too much
        } finally {
            writer.interrupt();
        }
    }

    /** Puts requests into the line until the client says that it has finished. */
    private void read(DataInputStream in, String line, BlockingQueue<Long> answers,
            Semaphore free) throws IOException {
        try {
            while (true) {
                long request = in.readLong();
                if (!free.tryAcquire()
                        || !queue.offer(line, () -> answer(answers, request))) {
                    throw new IOException("too many open requests");
                }
            }
        } catch (EOFException e) {
            // no more requests, but answers may still be missing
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
    private static void answer(BlockingQueue<Long> answers, long request) {
        try {
            Thread.sleep(5);                       // the work
            answers.add(request);                  // there is always room
        } catch (InterruptedException e) {
            // nobody interrupts the workers
        }
    }

    /** One thread for each connection writes. Only this one may have to wait. */
    private static void write(Socket s, BlockingQueue<Long> answers, Semaphore free) {
        try {
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            while (true) {
                out.writeLong(answers.take());
                free.release();                    // this request is finished
            }
        } catch (IOException | InterruptedException e) {
            // the connection is over
        }
    }
}
