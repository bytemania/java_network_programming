package com.net.ch4;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** One write is not one read: what read, readNBytes and readFully return. */
public class PartialReads {

    /** The numbers behind the printed lines, for tests. */
    record Findings(List<Integer> sizes, int available, int firstRead, int rest,
            IOException eof) { }

    static void main() throws Exception {
        run(100, IO::println);
    }

    /** gapMs is the pause between the two pieces of the 10-byte header. */
    static Findings run(long gapMs, Consumer<String> log) throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback);
                Socket sender = new Socket(loopback, listener.getLocalPort());
                Socket receiver = listener.accept()) {
            OutputStream out = sender.getOutputStream();
            InputStream in = receiver.getInputStream();

            // 1. One write of 1 MiB, read with a 256 KiB buffer
            Thread.ofVirtual().start(() -> write(out, new byte[1 << 20], 0));
            byte[] buf = new byte[256 * 1024];
            List<Integer> sizes = new ArrayList<>();
            for (int total = 0; total < 1 << 20; ) {
                int n = in.read(buf);
                sizes.add(n);
                total += n;
            }
            log.accept("1 MiB in one write took " + sizes.size() + " reads of:");
            log.accept("  " + sizes.toString().replaceAll("[\\[\\],]", ""));

            // 2. A 10-byte header that arrives in two pieces, gapMs apart
            Thread.ofVirtual().start(() -> {
                write(out, new byte[6], 0);
                write(out, new byte[4], gapMs);
            });
            int available = in.available();
            log.accept("available() before reading: " + available);
            int n = in.read(new byte[10]);
            log.accept("read(byte[10]) returned " + n + " bytes");
            int rest = in.readNBytes(10 - n).length;
            log.accept("the other " + rest + " came with readNBytes");

            // 3. readFully waits for all 10 bytes, or fails at end of stream
            Thread.ofVirtual().start(() -> {
                write(out, new byte[6], 0);
                write(out, new byte[4], gapMs);
            });
            DataInputStream data = new DataInputStream(in);
            data.readFully(new byte[10]);
            log.accept("readFully(byte[10]) returned all 10 bytes");
            write(out, new byte[3], 0);
            sender.shutdownOutput();                      // FIN after 3 bytes
            IOException eof = null;
            try {
                data.readFully(new byte[10]);
            } catch (IOException e) {
                eof = e;
                log.accept("readFully with 3 bytes and a FIN: " + e);
            }
            return new Findings(sizes, available, n, rest, eof);
        }
    }

    static void write(OutputStream out, byte[] b, long delayMs) {
        try {
            Thread.sleep(delayMs);
            out.write(b);
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
