package com.net.ch11;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.IntSupplier;

/** Sends a file from any position. Each connection breaks after some bytes. */
class FileDesk implements AutoCloseable {

    static final int HASH = 32;
    static final Duration DEADLINE = Duration.ofSeconds(10);

    final ServerSocket listener =
            new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    private final IntSupplier life;                  // bytes until it breaks
    volatile byte[] file;
    final AtomicLong sent = new AtomicLong();        // to all clients together

    FileDesk(byte[] file, IntSupplier life) throws IOException {
        this.file = file;
        this.life = life;
        Thread.ofVirtual().start(this::accept);
    }

    private void accept() {
        try {
            while (true) {
                Socket s = listener.accept();
                Thread worker = Thread.ofVirtual().start(() -> serve(s));
                Thread.ofVirtual().start(() -> watch(worker, s));
            }
        } catch (IOException e) {
            // closed
        }
    }

    /** Waits for the worker until the deadline. Then it closes the connection. */
    private static void watch(Thread worker, Socket s) {
        try (s) {
            worker.join(DEADLINE);
        } catch (InterruptedException | IOException e) {
            // it is over either way
        }
    }

    /** Request: hash, offset (8). Answer: hash, size (8), offset (8), the bytes. */
    private void serve(Socket s) {
        try (s) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            byte[] wanted = in.readNBytes(HASH);
            long offset = in.readLong();
            byte[] now = file;
            byte[] hash = sha256(now);
            if (!Arrays.equals(wanted, hash) || offset < 0 || offset > now.length) {
                offset = 0;                          // another file: from the start
            }
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            out.write(hash);
            out.writeLong(now.length);
            out.writeLong(offset);
            int count = Math.min(now.length - (int) offset, life.getAsInt());
            out.write(now, (int) offset, count);
            sent.addAndGet(count);
        } catch (IOException e) {
            // the client has gone, or its time is over
        }
    }

    /** The name of a file: the hash of its content. */
    static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() throws IOException {
        listener.close();
    }
}
