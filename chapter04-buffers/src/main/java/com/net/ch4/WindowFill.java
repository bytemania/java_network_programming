package com.net.ch4;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/** Fills the send and receive buffers until the writer blocks, then drains them. */
public class WindowFill {

    static final int BUFFER = 64 * 1024;          // asked for on both sides

    /** What the experiment found out. */
    record Result(long blockedAfter, Thread.State blockedState, long finalWritten) { }

    static void main() throws Exception {
        run(BUFFER, 500, 80, IO::println);
    }

    /**
     * Phase 1: nobody reads, wait until the writer makes no progress for pollMillis.
     * Phase 2: the server reads 16 KiB every 50 ms for the given number of rounds.
     */
    static Result run(int buffer, long pollMillis, int rounds, Consumer<String> log)
            throws Exception {
        AtomicLong written = new AtomicLong();
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket()) {
            listener.setReceiveBufferSize(buffer);  // before bind: sets window scale
            listener.bind(new InetSocketAddress(loopback, 0), 50);
            Socket client = new Socket();
            client.setSendBufferSize(buffer);
            client.connect(listener.getLocalSocketAddress(), 2_000);
            try (client; Socket server = listener.accept()) {
                log.accept("asked %d; SO_SNDBUF %d, SO_RCVBUF %d".formatted(buffer,
                        client.getSendBufferSize(), server.getReceiveBufferSize()));
                Thread writer = Thread.ofPlatform().name("writer")
                        .start(() -> writeForever(client, written));

                // Phase 1: nobody reads; wait until the writer stops making progress
                long last = -1;
                while (written.get() != last) {
                    last = written.get();
                    Thread.sleep(pollMillis);
                }
                Thread.State state = writer.getState();
                log.accept("writer blocked after %,d bytes, thread state %s"
                        .formatted(last, state));
                for (String line : queues(client.getLocalPort())) {
                    log.accept("  " + line);
                }

                // Phase 2: the server reads 16 KiB every 50 ms, about 320 KiB/s
                InputStream in = server.getInputStream();
                byte[] chunk = new byte[16 * 1024];
                long start = System.nanoTime(), before = written.get();
                int every = Math.max(1, rounds / 4);
                for (int i = 1; i <= rounds; i++) {
                    in.readNBytes(chunk, 0, chunk.length);
                    Thread.sleep(50);
                    if (i % every == 0) {
                        double s = (System.nanoTime() - start) / 1e9;
                        log.accept("reader %4.1f s: writer at %,d bytes, %,.0f KiB/s"
                                .formatted(s, written.get(),
                                        (written.get() - before) / 1024.0 / s));
                    }
                }
                return new Result(last, state, written.get());
            }
        }
    }

    static void writeForever(Socket s, AtomicLong written) {
        byte[] block = new byte[4 * 1024];
        try {
            OutputStream out = s.getOutputStream();
            while (true) {
                out.write(block);                     // blocks when buffers are full
                written.addAndGet(block.length);
            }
        } catch (IOException e) {
            // the socket was closed at the end of run
        }
    }

    /** The header and the two lines of a connection, from netstat (macOS) or ss (Linux). */
    static List<String> queues(int port) throws IOException, InterruptedException {
        boolean mac = System.getProperty("os.name").startsWith("Mac");
        List<String> command = mac ? List.of("netstat", "-an", "-p", "tcp")
                : List.of("ss", "-tan");
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        String all = new String(p.getInputStream().readAllBytes());
        p.waitFor();
        return filter(List.of(all.split("\n")), port, mac);
    }

    /** Keeps the header line and the lines that mention the port. */
    static List<String> filter(List<String> lines, int port, boolean mac) {
        String header = mac ? "Proto Recv-Q Send-Q" : "State Recv-Q Send-Q";
        String suffix = (mac ? "." : ":") + port;
        return lines.stream()
                .map(l -> l.trim().replaceAll("\\s+", " "))
                .filter(l -> l.startsWith(header) || (l + " ").contains(suffix + " "))
                .toList();
    }
}
