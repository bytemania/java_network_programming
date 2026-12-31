package com.net.ch4;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;

/** Sends a file four ways and measures time and the sender's CPU time. */
public class ZeroCopy {

    static final long SIZE = 512L << 20;                   // 512 MiB
    static final int RUNS = 5;
    static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();

    interface Sender {
        void send(Path file, SocketChannel out) throws IOException;
    }

    /** The median of the runs of one method. */
    record Result(String name, double wallMs, double mibPerSecond, double cpuMs) {
        @Override
        public String toString() {
            return "%-29s median %5.0f ms, %5.0f MiB/s, sender CPU %4.0f ms"
                    .formatted(name, wallMs, mibPerSecond, cpuMs);
        }
    }

    /** Usage: ZeroCopy [size-in-MiB]; the default is 512. */
    static void main(String[] args) throws Exception {
        long size = (args.length > 0 ? Long.parseLong(args[0]) : SIZE >> 20) << 20;
        Path file = Files.createTempFile("zerocopy", ".bin");
        try {
            createFile(file, size);
            IO.println(measure("stream copy, 8 KiB array", file,
                    (f, out) -> streamCopy(f, out, 8 * 1024), RUNS));
            IO.println(measure("stream copy, 64 KiB array", file,
                    (f, out) -> streamCopy(f, out, 64 * 1024), RUNS));
            IO.println(measure("channel copy, 64 KiB direct", file, ZeroCopy::channelCopy,
                    RUNS));
            IO.println(measure("FileChannel.transferTo", file, ZeroCopy::transferTo, RUNS));
        } finally {
            Files.delete(file);
        }
    }

    /** Writes a file of the given size (a multiple of 1 MiB) of zero bytes. */
    static void createFile(Path file, long size) throws IOException {
        try (FileChannel f = FileChannel.open(file, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            ByteBuffer block = ByteBuffer.allocate(1 << 20);
            for (long i = 0; i < size; i += block.capacity()) {
                f.write(block.clear());
            }
        }
    }

    /** Copies through a heap array of {@code size} bytes. */
    static void streamCopy(Path file, SocketChannel out, int size)
            throws IOException {
        try (InputStream in = new FileInputStream(file.toFile())) {
            OutputStream sock = out.socket().getOutputStream();
            byte[] buf = new byte[size];
            for (int n; (n = in.read(buf)) > 0; ) {
                sock.write(buf, 0, n);                    // file -> heap -> kernel
            }
        }
    }

    static void channelCopy(Path file, SocketChannel out) throws IOException {
        try (FileChannel in = FileChannel.open(file)) {
            ByteBuffer buf = ByteBuffer.allocateDirect(64 * 1024);
            while (in.read(buf.clear()) > 0) {
                buf.flip();
                while (buf.hasRemaining()) {
                    out.write(buf);
                }
            }
        }
    }

    static void transferTo(Path file, SocketChannel out) throws IOException {
        try (FileChannel in = FileChannel.open(file)) {
            long position = 0, size = in.size();
            while (position < size) {                         // may send less
                position += in.transferTo(position, size - position, out);
            }
        }
    }

    /** Sends the file the given number of times; reports the median of the runs. */
    static Result measure(String name, Path file, Sender sender, int runs) throws Exception {
        long size = Files.size(file);
        double[] wall = new double[runs], cpu = new double[runs];
        InetAddress loopback = InetAddress.getLoopbackAddress();
        for (int run = 0; run < runs; run++) {
            try (ServerSocketChannel listener = ServerSocketChannel.open()
                        .bind(new InetSocketAddress(loopback, 0));
                    SocketChannel out =
                            SocketChannel.open(listener.getLocalAddress());
                    SocketChannel in = listener.accept()) {
                long[] received = {0};
                Thread reader = Thread.ofPlatform().start(() -> received[0] = discard(in));
                long t0 = System.nanoTime(), c0 = THREADS.getCurrentThreadCpuTime();
                sender.send(file, out);
                out.shutdownOutput();
                reader.join();
                wall[run] = (System.nanoTime() - t0) / 1e6;
                cpu[run] = (THREADS.getCurrentThreadCpuTime() - c0) / 1e6;
                if (received[0] != size) {
                    throw new IllegalStateException(name + ": sent " + size
                            + " bytes, receiver counted " + received[0]);
                }
            }
        }
        Arrays.sort(wall);
        Arrays.sort(cpu);
        double median = wall[runs / 2];
        return new Result(name, median, (size >> 20) / (median / 1000), cpu[runs / 2]);
    }

    /** Reads and throws away everything until the end of the stream; returns the count. */
    static long discard(SocketChannel in) {
        ByteBuffer buf = ByteBuffer.allocateDirect(1 << 20);
        long total = 0;
        try {
            for (int n; (n = in.read(buf.clear())) >= 0; ) {
                total += n;
            }
            return total;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
