package com.net.ch11;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.function.IntSupplier;

/** Sends a file from any position. Each connection breaks after some bytes. */
class FileDesk implements AutoCloseable {

    static final int HASH = 32;
    static final int TIMEOUT = 5_000;                // for one read, in ms

    final ServerSocket listener =
            new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    private final IntSupplier life;                  // bytes until it breaks
    volatile byte[] file;
    volatile long sent;                              // only one client at a time

    FileDesk(byte[] file, IntSupplier life) throws IOException {
        this.file = file;
        this.life = life;
        Thread.ofVirtual().start(this::serve);
    }

    /** Request: hash, offset (8). Answer: hash, size (8), offset (8), the bytes. */
    private void serve() {
        while (!listener.isClosed()) {
            try (Socket s = listener.accept()) {
                s.setSoTimeout(TIMEOUT);             // a silent client blocks all others
                DataInputStream in = new DataInputStream(s.getInputStream());
                byte[] wanted = in.readNBytes(HASH);
                long offset = in.readLong();
                byte[] now = file;
                byte[] hash = sha256(now);
                if (!Arrays.equals(wanted, hash)
                        || offset < 0 || offset > now.length) {
                    offset = 0;                      // another file: from the start
                }
                DataOutputStream out = new DataOutputStream(s.getOutputStream());
                out.write(hash);
                out.writeLong(now.length);
                out.writeLong(offset);
                int count = Math.min(now.length - (int) offset, life.getAsInt());
                out.write(now, (int) offset, count);
                sent += count;
            } catch (IOException e) {
                // the client has gone, or the desk is closed
            }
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
