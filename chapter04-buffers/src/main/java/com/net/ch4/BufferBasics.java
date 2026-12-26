package com.net.ch4;

import java.io.IOException;
import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Consumer;

/** Position, limit and capacity; byte order; heap, direct and hidden buffers. */
public class BufferBasics {

    /** The three indexes of a buffer after one step, and what remains. */
    record Step(String name, int position, int limit, int capacity, int remaining) {
        String line() {
            return "%-13s position %2d  limit %2d  capacity %2d  remaining %2d".formatted(
                    name, position, limit, capacity, remaining);
        }
    }

    /**
     * Direct memory as the MXBean sees it, and the "Other" category of Native Memory
     * Tracking, which is null unless the JVM runs with -XX:NativeMemoryTracking=summary
     * and jcmd is available.
     */
    record Pool(String when, long count, long bytes, String nativeOther) { }

    record Findings(List<Step> steps, String bigEndian, String littleEndian,
            ByteOrder defaultOrder, ByteOrder nativeOrder, List<Pool> pools) { }

    static void main() throws Exception {
        run(IO::println);
    }

    static Findings run(Consumer<String> log) throws Exception {
        List<Step> steps = new ArrayList<>();
        ByteBuffer b = ByteBuffer.allocate(16);
        step(steps, log, "allocate(16)", b);
        b.put("HELLO".getBytes(StandardCharsets.US_ASCII));
        step(steps, log, "put 5 bytes", b);
        b.flip();
        step(steps, log, "flip", b);
        b.get(new byte[3]);
        step(steps, log, "get 3 bytes", b);
        b.compact();
        step(steps, log, "compact", b);
        b.clear();
        step(steps, log, "clear", b);

        HexFormat hex = HexFormat.of();
        String big = hex.formatHex(ByteBuffer.allocate(4).putInt(1).array());
        log.accept("putInt(1) big-endian:    " + big);
        ByteBuffer little = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN);
        String lit = hex.formatHex(little.putInt(1).array());
        log.accept("putInt(1) little-endian: " + lit);
        log.accept("default order " + b.order() + ", native order "
                + ByteOrder.nativeOrder());

        List<Pool> pools = new ArrayList<>();
        pools.add(pool("at start", log));
        ByteBuffer direct = ByteBuffer.allocateDirect(1 << 20);
        pools.add(pool("after allocateDirect(1 MiB)", log));

        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(loopback, 0));
                SocketChannel out = SocketChannel.open(listener.getLocalAddress());
                SocketChannel in = listener.accept()) {
            Thread.ofVirtual().start(() -> drain(in, direct));
            ByteBuffer heap = ByteBuffer.allocate(4 << 20);   // 4 MiB on the heap
            while (heap.hasRemaining()) {
                out.write(heap);
            }
            pools.add(pool("after writing a 4 MiB heap buffer", log));
        }
        return new Findings(steps, big, lit, b.order(), ByteOrder.nativeOrder(), pools);
    }

    static void step(List<Step> steps, Consumer<String> log, String name, ByteBuffer b) {
        Step s = new Step(name, b.position(), b.limit(), b.capacity(), b.remaining());
        steps.add(s);
        log.accept(s.line());
    }

    /** The direct pool as the MXBean sees it, and native memory as NMT sees it. */
    static Pool pool(String when, Consumer<String> log) throws IOException {
        log.accept(when + ":");
        long count = 0;
        long used = 0;
        for (BufferPoolMXBean p
                : ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class)) {
            if (p.getName().equals("direct")) {
                count = p.getCount();
                used = p.getMemoryUsed();
                log.accept("  BufferPoolMXBean direct: %d buffer(s), %,d bytes"
                        .formatted(count, used));
            }
        }
        String other = nativeOther();
        if (other != null) {
            log.accept("  native memory, " + other);
        }
        return new Pool(when, count, used, other);
    }

    /** The "Other" line of jcmd VM.native_memory (needs NMT switched on), or null. */
    static String nativeOther() throws IOException {
        long pid = ProcessHandle.current().pid();
        Process jcmd;
        try {
            jcmd = new ProcessBuilder("jcmd", Long.toString(pid),
                    "VM.native_memory", "summary").redirectErrorStream(true).start();
        } catch (IOException e) {
            return null;                                      // no jcmd on the path
        }
        for (String line : new String(jcmd.getInputStream().readAllBytes()).split("\n")) {
            if (line.contains("Other (")) {
                return line.replace("-", "").trim();
            }
        }
        return null;
    }

    static void drain(SocketChannel in, ByteBuffer buffer) {
        try {
            while (in.read(buffer.clear()) >= 0) {
                // discard
            }
        } catch (IOException e) {
            // closed
        }
    }
}
