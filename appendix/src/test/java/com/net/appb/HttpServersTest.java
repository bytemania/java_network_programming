package com.net.appb;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class HttpServersTest {

    @TempDir
    static Path base;
    static byte[] big;
    static Path root;

    /** The status codes that both servers give to the probes, from the book. */
    static final Map<String, String> EXPECTED = new LinkedHashMap<>();

    static {
        String[] table = {
            "GET, then close=200", "HEAD=200", "three requests at once=200 200 200",
            "HEAD /echo, then GET=405 200", "absolute URL=200", "HTTP/1.0 without Host=200",
            "no such file=404", "/../secret.txt=404", "/%2e%2e/secret.txt=404",
            "//etc/passwd=404", "link out of the root=404", "/.env=404",
            "POST to a file=405", "DELETE=501", "no Host=400", "two Hosts=400",
            "space before the colon=400", "line ends with LF only=400",
            "length and chunked=400", "two different lengths=400", "length +5=400",
            "chunked=411", "body of 1 MB=413", "target of 9000 bytes=414",
            "headers of 20 kB=431", "HTTP/3.0=505", "half a request=408"};
        for (String row : table) {
            int eq = row.lastIndexOf('=');
            EXPECTED.put(row.substring(0, eq), row.substring(eq + 1));
        }
    }

    @BeforeAll
    static void site() throws IOException {
        root = Files.createDirectory(base.resolve("root"));
        Files.writeString(base.resolve("secret.txt"), "outside");
        Files.writeString(root.resolve("index.html"), "<h1>Hello</h1>\n");
        Files.writeString(root.resolve(".env"), "PASSWORD=x");
        Files.createSymbolicLink(root.resolve("link"), base.resolve("secret.txt"));
        big = new byte[2 << 20];
        new Random(1).nextBytes(big);
        Files.write(root.resolve("big.bin"), big);
    }

    /** Either server, started on a free port. */
    record Running(String name, AutoCloseable server, int port, Counter connections) { }

    interface Counter {
        int get();
    }

    static Running start(String kind) throws Exception {
        FileSite site = new FileSite(root);
        if (kind.equals("sockets")) {
            SocketHttpServer s = new SocketHttpServer(site, 0);
            Thread.ofPlatform().daemon().start(s);
            return new Running(kind, s, s.listener.getLocalPort(), s::connections);
        }
        NioHttpServer n = new NioHttpServer(site, 0);
        Thread.ofPlatform().daemon().start(n);
        return new Running(kind, n, ((InetSocketAddress) n.address()).getPort(),
                n::connections);
    }

    private static void awaitNoConnections(Running r) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (r.connections().get() != 0 && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertThat(r.connections().get()).as("%s: open connections", r.name()).isZero();
    }

    @Test
    void bothServersGiveTheSameBytesAndTheCodesOfTheBook() throws Exception {
        List<String> lines = new ArrayList<>();
        HttpProbes.Report report = HttpProbes.run(false, 10, lines::add);

        assertThat(report.rows()).hasSameSizeAs(HttpProbes.PROBES);
        for (HttpProbes.Row row : report.rows()) {
            assertThat(row.equal()).as("%s: same bytes", row.request()).isTrue();
            assertThat(row.sockets()).as("%s: sockets", row.request())
                    .isEqualTo(EXPECTED.get(row.request()));
            assertThat(row.nio()).as("%s: NIO", row.request())
                    .isEqualTo(EXPECTED.get(row.request()));
        }
        assertThat(report.socketsCorrect()).isEqualTo(10 * 21);
        assertThat(report.nioCorrect()).isEqualTo(10 * 21);
        assertThat(lines.getFirst()).startsWith("request");
        assertThat(lines.getLast()).isEqualTo("NIO: 10 clients, 210 of 210 answers correct");
    }

    @ParameterizedTest
    @ValueSource(strings = {"sockets", "nio"})
    void pipelinedFilesAreAnsweredInOrderAndIntact(String kind) throws Exception {
        Running r = start(kind);
        try (AutoCloseable server = r.server()) {
            String request = "GET /big.bin HTTP/1.1\r\nHost: a\r\n\r\n";
            String last = "GET /index.html HTTP/1.1\r\nHost: a\r\nConnection: close\r\n\r\n";
            byte[] all = exchange(r.port(), request + request + last);

            List<byte[]> bodies = bodies(all);
            assertThat(bodies).hasSize(3);
            assertThat(bodies.get(0)).isEqualTo(big);
            assertThat(bodies.get(1)).isEqualTo(big);
            assertThat(new String(bodies.get(2), StandardCharsets.UTF_8))
                    .isEqualTo("<h1>Hello</h1>\n");
        }
    }

    /** Sends the bytes in one thread and reads until the server closes. */
    private static byte[] exchange(int port, String request) throws Exception {
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.setSoTimeout(10_000);
            Thread writer = Thread.ofVirtual().start(() -> {
                try {
                    s.getOutputStream().write(request.getBytes(StandardCharsets.ISO_8859_1));
                } catch (IOException e) {
                    // the server closed first
                }
            });
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            s.getInputStream().transferTo(out);
            writer.join();
            return out.toByteArray();
        }
    }

    /** Cuts a stream of responses into bodies, using each Content-Length. */
    private static List<byte[]> bodies(byte[] all) {
        List<byte[]> bodies = new ArrayList<>();
        Pattern length = Pattern.compile("Content-Length: (\\d+)");
        int at = 0;
        while (at < all.length) {
            String rest = new String(all, at, Math.min(600, all.length - at),
                    StandardCharsets.ISO_8859_1);
            int end = rest.indexOf("\r\n\r\n");
            Matcher m = length.matcher(rest.substring(0, end));
            assertThat(m.find()).isTrue();
            int n = Integer.parseInt(m.group(1));
            int start = at + end + 4;
            bodies.add(Arrays.copyOfRange(all, start, start + n));
            at = start + n;
        }
        return bodies;
    }

    @ParameterizedTest
    @ValueSource(strings = {"sockets", "nio"})
    void aRefusedBodyIsStillAnsweredWhenTheClientSendsEverything(String kind) throws Exception {
        // RFC 9112, 9.6: without drain, the reset could destroy the 413 before it is read
        Running r = start(kind);
        try (AutoCloseable server = r.server()) {
            int answered = 0;
            try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
                List<Future<String>> results = new ArrayList<>();
                for (int i = 0; i < 20; i++) {
                    results.add(pool.submit(() -> HttpProbes.send(r.port(),
                            HttpProbes.POST + "Content-Length: 1000000\r\n"
                            + HttpProbes.CLOSE + "x".repeat(1_000_000))));
                }
                for (Future<String> f : results) {
                    answered += HttpProbes.codes(f.get()).equals("413") ? 1 : 0;
                }
            }
            assertThat(answered).isEqualTo(20);
            awaitNoConnections(r);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"sockets", "nio"})
    void connectionsAreReleasedAfterClientsLeave(String kind) throws Exception {
        Running r = start(kind);
        try (AutoCloseable server = r.server()) {
            try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
                List<Future<Integer>> clients = new ArrayList<>();
                for (int i = 0; i < 20; i++) {
                    clients.add(pool.submit(() -> HttpProbes.client(r.port(), big)));
                }
                for (Future<Integer> f : clients) {
                    assertThat(f.get()).isEqualTo(21);
                }
            }
            awaitNoConnections(r);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"sockets", "nio"})
    void closeEndsTheAcceptLoopAndOpenConnections(String kind) throws Exception {
        Running r = start(kind);
        Socket s = new Socket("127.0.0.1", r.port());
        s.setSoTimeout(5_000);
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (r.connections().get() != 1 && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertThat(r.connections().get()).isEqualTo(1);
        r.server().close();
        try {
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        } catch (SocketException e) {
            assertThat(e.getMessage()).containsIgnoringCase("reset");
        }
        s.close();
    }

    @Test
    void idleAndNeverReadingClientsAreClosedAfterFiveSeconds() throws Exception {
        List<Future<Long>> idle = new ArrayList<>();
        List<Future<Long>> mute = new ArrayList<>();
        List<Running> servers = List.of(start("sockets"), start("nio"));
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Running r : servers) {
                idle.add(pool.submit(() -> secondsUntilClosed(r.port(), false)));
                mute.add(pool.submit(() -> secondsUntilClosed(r.port(), true)));
            }
            for (Future<Long> f : idle) {
                assertThat(f.get()).as("idle connection, ms").isBetween(4_500L, 7_500L);
            }
            for (Future<Long> f : mute) {
                assertThat(f.get()).as("client that never reads, ms").isBetween(4_500L, 8_500L);
            }
        } finally {
            for (Running r : servers) {
                r.server().close();
            }
        }
    }

    /** Milliseconds until the server ends the connection of a silent or a non-reading client. */
    private static long secondsUntilClosed(int port, boolean sendsWithoutReading) throws Exception {
        long start = System.nanoTime();
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.setSoTimeout(15_000);
            if (!sendsWithoutReading) {
                assertThat(s.getInputStream().read()).isEqualTo(-1);   // closed without a word
            } else {
                byte[] post = ("POST /echo HTTP/1.1\r\nHost: a\r\nContent-Length: 16000\r\n\r\n"
                        + "x".repeat(16_000)).getBytes(StandardCharsets.ISO_8859_1);
                try {
                    while (true) {                    // never reads: the answers pile up
                        s.getOutputStream().write(post);
                    }
                } catch (IOException e) {
                    // the server closed the connection under the write
                }
            }
        }
        return (System.nanoTime() - start) / 1_000_000;
    }
}
