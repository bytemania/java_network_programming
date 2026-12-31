package com.net.appb;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.SimpleFileServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Sends the same bytes to both servers, and to the server of the JDK. */
public class HttpProbes {

    static final String GET = "GET / HTTP/1.1\r\nHost: a\r\n";
    static final String POST = "POST /echo HTTP/1.1\r\nHost: a\r\n";
    static final String CLOSE = "Connection: close\r\n\r\n";

    static final String[][] PROBES = {
        {"GET, then close", GET + CLOSE},
        {"HEAD", "HEAD / HTTP/1.1\r\nHost: a\r\n" + CLOSE},
        {"three requests together", GET + "\r\n" + POST + "Content-Length: 2\r\n\r\nok"
                + GET + CLOSE},
        {"HEAD /echo, then GET", "HEAD /echo HTTP/1.1\r\nHost: a\r\n\r\n"
                + GET + CLOSE},
        {"absolute URL", "GET http://a/ HTTP/1.1\r\nHost: a\r\n" + CLOSE},
        {"HTTP/1.0 without Host", "GET / HTTP/1.0\r\n\r\n"},
        {"no such file", "GET /none HTTP/1.1\r\nHost: a\r\n" + CLOSE},
        {"/../secret.txt", "GET /../secret.txt HTTP/1.1\r\nHost: a\r\n" + CLOSE},
        {"/%2e%2e/secret.txt",
                "GET /%2e%2e/secret.txt HTTP/1.1\r\nHost: a\r\n" + CLOSE},
        {"//etc/passwd", "GET //etc/passwd HTTP/1.1\r\nHost: a\r\n" + CLOSE},
        {"link out of the root", "GET /link HTTP/1.1\r\nHost: a\r\n" + CLOSE},
        {"/.env", "GET /.env HTTP/1.1\r\nHost: a\r\n" + CLOSE},
        {"POST to a file", "POST / HTTP/1.1\r\nHost: a\r\n" + CLOSE},
        {"DELETE", "DELETE / HTTP/1.1\r\nHost: a\r\n" + CLOSE},
        {"no Host", "GET / HTTP/1.1\r\n" + CLOSE},
        {"two Hosts", GET + "Host: b\r\n" + CLOSE},
        {"space before the colon", GET + "Content-Length : 0\r\n" + CLOSE},
        {"line ends with LF only", "GET / HTTP/1.1\nHost: a\nConnection: close\n\n"},
        {"length and chunked", POST + "Content-Length: 5\r\n"
                + "Transfer-Encoding: chunked\r\n" + CLOSE + "0\r\n\r\n"},
        {"two different lengths", POST + "Content-Length: 5\r\n"
                + "Content-Length: 6\r\n" + CLOSE + "hello!"},
        {"length +5", POST + "Content-Length: +5\r\n" + CLOSE + "hello"},
        {"chunked", POST + "Transfer-Encoding: chunked\r\n" + CLOSE
                + "0\r\n\r\n"},
        {"body of 1 MB", POST + "Content-Length: 1000000\r\n" + CLOSE
                + "x".repeat(1_000_000)},
        {"target of 9000 bytes", "GET /" + "x".repeat(9_000) + " HTTP/1.1\r\n"
                + "Host: a\r\n" + CLOSE},
        {"headers of 20 kB", GET + "X: " + "x".repeat(20_000) + "\r\n" + CLOSE},
        {"HTTP/3.0", "GET / HTTP/3.0\r\nHost: a\r\n" + CLOSE},
        {"half a request", "GET / HTT"},
    };

    /** One probe: the status codes from each server, and whether the bytes were equal. */
    record Row(String request, String sockets, String nio, boolean equal, String jdk) {
        String line() {
            return "%-24s %-13s %-13s %-6s %s".formatted(request, sockets, nio,
                    equal ? "yes" : "NO", jdk);
        }
    }

    /** All probes, and how many answers the honest clients got right (21 per client). */
    record Report(List<Row> rows, int clients, int socketsCorrect, int nioCorrect) { }

    static void main() throws Exception {
        run(true, 100, IO::println);
    }

    /**
     * Runs the probes against both servers, and the honest clients against each.
     * With {@code includeJdk} the probes also go to the JDK's SimpleFileServer, which takes
     * seven seconds for the last probe, because it never ends a half request.
     */
    static Report run(boolean includeJdk, int clientCount, Consumer<String> log)
            throws Exception {
        Path base = Files.createTempDirectory("site");
        try {
            Path root = Files.createDirectory(base.resolve("root"));
            Files.writeString(base.resolve("secret.txt"), "outside");
            Files.writeString(root.resolve("index.html"), "<h1>Hello</h1>\n");
            Files.writeString(root.resolve(".env"), "PASSWORD=x");
            Files.createSymbolicLink(root.resolve("link"), base.resolve("secret.txt"));
            byte[] big = new byte[2 << 20];
            new Random(1).nextBytes(big);
            Files.write(root.resolve("big.bin"), big);
            return run(root, big, includeJdk, clientCount, log);
        } finally {
            try (Stream<Path> files = Files.walk(base)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }

    private static Report run(Path root, byte[] big, boolean includeJdk, int clientCount,
            Consumer<String> log) throws Exception {
        HttpServer jdk = includeJdk ? SimpleFileServer.createFileServer(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0),
                root.toRealPath(), SimpleFileServer.OutputLevel.NONE) : null;
        try (SocketHttpServer sockets = new SocketHttpServer(new FileSite(root), 0);
                NioHttpServer nio = new NioHttpServer(new FileSite(root), 0);
                ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            Thread.ofPlatform().daemon().start(sockets);
            Thread.ofPlatform().daemon().start(nio);
            if (jdk != null) {
                jdk.start();
            }
            int socketsPort = sockets.listener.getLocalPort();
            int nioPort = nio.listener.socket().getLocalPort();
            int jdkPort = jdk == null ? 0 : jdk.getAddress().getPort();

            log.accept("%-24s %-13s %-13s %-6s %s".formatted(
                    "request", "sockets", "NIO", "equal", "JDK"));
            List<Future<Row>> pending = new ArrayList<>();
            for (String[] probe : PROBES) {
                pending.add(pool.submit(() -> {
                    String a = send(socketsPort, probe[1]);
                    String b = send(nioPort, probe[1]);
                    String j = includeJdk ? codes(send(jdkPort, probe[1])) : "-";
                    return new Row(probe[0], codes(a), codes(b), a.equals(b), j);
                }));
            }
            List<Row> rows = new ArrayList<>();
            for (Future<Row> f : pending) {
                rows.add(f.get());
                log.accept(rows.getLast().line());
            }
            int[] correct = new int[2];
            int[] ports = {socketsPort, nioPort};
            for (int i = 0; i < 2; i++) {
                int port = ports[i];
                List<Future<Integer>> clients = new ArrayList<>();
                for (int c = 0; c < clientCount; c++) {
                    clients.add(pool.submit(() -> client(port, big)));
                }
                for (Future<Integer> f : clients) {
                    correct[i] += f.get();
                }
                log.accept("%s: %d clients, %d of %d answers correct".formatted(
                        i == 0 ? "sockets" : "NIO", clientCount, correct[i],
                        clientCount * 21));
            }
            return new Report(rows, clientCount, correct[0], correct[1]);
        } finally {
            if (jdk != null) {
                jdk.stop(0);
            }
        }
    }

    /** Sends raw bytes and reads until the server closes or 7 seconds pass. */
    static String send(int port, String request) {
        ByteArrayOutputStream answer = new ByteArrayOutputStream();
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            s.setSoTimeout(7_000);
            Thread writer = Thread.ofVirtual().start(() -> {
                try {
                    s.getOutputStream().write(
                            request.getBytes(StandardCharsets.ISO_8859_1));
                } catch (IOException e) {
                    // the server has refused the rest
                }
            });
            s.getInputStream().transferTo(answer);
            writer.join();
        } catch (IOException | InterruptedException e) {
            answer.writeBytes("!".getBytes(StandardCharsets.US_ASCII));
        }
        return answer.toString(StandardCharsets.ISO_8859_1)
                .replaceAll("Date: [^\r]*", "Date: ...");
    }

    /** The status codes; "!" is a reset or a timeout instead of a clean end. */
    static String codes(String answer) {
        Matcher m = Pattern.compile("HTTP/1.1 (\\d+)|(!)$").matcher(answer);
        List<String> codes = new ArrayList<>();
        while (m.find()) {
            codes.add(m.group(1) != null ? m.group(1) : "!");
        }
        return codes.isEmpty() ? "none" : String.join(" ", codes);
    }

    /** One client of the JDK: 20 small answers and a file, on one connection. */
    static int client(int port, byte[] big) throws Exception {
        int correct = 0;
        String base = "http://127.0.0.1:" + port;
        try (HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).build()) {
            var post = java.net.http.HttpRequest.newBuilder(
                    URI.create(base + "/echo"));
            for (int i = 0; i < 20; i++) {
                String text = "message " + i;
                String answer = http.send(post.POST(BodyPublishers.ofString(text))
                        .build(), BodyHandlers.ofString()).body();
                correct += answer.equals(text) ? 1 : 0;
            }
            var get = java.net.http.HttpRequest.newBuilder(
                    URI.create(base + "/big.bin"));
            byte[] file = http.send(get.build(), BodyHandlers.ofByteArray()).body();
            correct += Arrays.equals(big, file) ? 1 : 0;
        }
        return correct;
    }
}
