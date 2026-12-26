package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VirtualFrameServerTest {

    // shortened deadlines so the tests do not take seconds
    private static final FrameServer.Limits FAST = new FrameServer.Limits(
            TimeUnit.MILLISECONDS.toNanos(300), TimeUnit.MILLISECONDS.toNanos(600),
            TimeUnit.MILLISECONDS.toNanos(800), 1_000);

    private final List<String> log = new CopyOnWriteArrayList<>();
    private VirtualFrameServer server;
    private InetSocketAddress address;

    @BeforeEach
    void start() throws Exception {
        startWith(FAST);
    }

    private void startWith(FrameServer.Limits limits) throws Exception {
        if (server != null) {
            server.close();
        }
        server = new VirtualFrameServer(limits, log::add);
        address = (InetSocketAddress) server.address();
        Thread.ofPlatform().daemon().name("accept").start(server);
    }

    @AfterEach
    void stop() throws IOException {
        server.close();
    }

    private Socket open() throws IOException {
        Socket s = new Socket(address.getAddress(), address.getPort());
        s.setSoTimeout(5_000);
        return s;
    }

    private String awaitLog(String fragment) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (System.nanoTime() < deadline) {
            for (String line : log) {
                if (line.contains(fragment)) {
                    return line;
                }
            }
            Thread.sleep(20);
        }
        throw new AssertionError("no log line with '%s' in %s".formatted(fragment, log));
    }

    private void awaitConnections(int expected) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (server.connections() != expected && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertThat(server.connections()).isEqualTo(expected);
    }

    @Test
    void honestClientsGetExactAnswers() throws Exception {
        for (int seed = 0; seed < 10; seed++) {
            FrameClients.honest(address, seed, 20);   // throws on a wrong answer
        }
        awaitConnections(0);
        assertThat(server.requests.get()).isEqualTo(200);
        assertThat(log).isEmpty();                   // an ordinary close is not logged
    }

    @Test
    void itAnswersLikeFrameServer() throws Exception {
        try (FrameServer other = new FrameServer(FAST, _ -> { })) {
            Thread.ofPlatform().daemon().start(other);
            InetSocketAddress otherAddress = FrameClients.address(other);
            for (int n : new int[] {0, 1, 4_096, FrameServer.MAX_RESPONSE}) {
                assertThat(answer(address, n)).isEqualTo(answer(otherAddress, n));
            }
        }
    }

    private static byte[] answer(InetSocketAddress a, int n) throws IOException {
        try (Socket s = FrameClients.open(a)) {
            s.setSoTimeout(5_000);
            s.getOutputStream().write(FrameClients.request(n));
            DataInputStream in = new DataInputStream(s.getInputStream());
            byte[] body = new byte[in.readInt()];
            in.readFully(body);
            return body;
        }
    }

    @Test
    void aHugeLengthIsRefused() throws Exception {
        try (Socket s = open()) {
            s.getOutputStream().write(new byte[] {0x7f, -1, -1, -1});
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        }
        awaitLog("request length 2147483647");
        awaitConnections(0);
    }

    @Test
    void onlyLengthFourIsAValidRequest() throws Exception {
        try (Socket s = open()) {
            s.getOutputStream().write(new byte[] {0, 0, 0, 8, 0, 0, 0, 1});
            // four bytes stay unread when the server refuses, so its close is a reset
            // (an exception here) and not a FIN (-1): both mean the connection ended
            try {
                assertThat(s.getInputStream().read()).isEqualTo(-1);
            } catch (java.net.SocketException e) {
                assertThat(e.getMessage()).containsIgnoringCase("reset");
            }
        }
        awaitLog("request length 8");
    }

    @Test
    void anAnswerLargerThanTheLimitIsRefused() throws Exception {
        try (Socket s = open()) {
            s.getOutputStream().write(FrameClients.request(FrameServer.MAX_RESPONSE + 1));
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        }
        awaitLog("response length " + (FrameServer.MAX_RESPONSE + 1));
    }

    @Test
    void aFrameThatNeverEndsHitsTheFrameDeadline() throws Exception {
        try (Socket s = open()) {
            s.getOutputStream().write(new byte[] {0, 0, 0});     // three bytes, then silence
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        }
        assertThat(awaitLog("frame deadline")).contains("3 bytes of a frame");
        awaitConnections(0);
    }

    @Test
    void aTruncatedFrameIsReportedAsSuch() throws Exception {
        try (Socket s = open()) {
            s.getOutputStream().write(new byte[] {0, 0});
            s.shutdownOutput();                       // a FIN in the middle of a frame
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        }
        awaitLog("truncated frame");
    }

    @Test
    void aClientThatNeverReadsHitsTheWriteDeadline() throws Exception {
        Socket s = open();
        Thread writer = Thread.ofVirtual().start(() -> {
            try {
                while (true) {
                    s.getOutputStream().write(FrameClients.request(FrameServer.MAX_RESPONSE));
                }
            } catch (IOException _) {
                // the server closed the connection
            }
        });
        awaitLog("write deadline");
        s.close();
        writer.join(5_000);
        awaitConnections(0);
    }

    @Test
    void aSilentConnectionIsClosedAsIdle() throws Exception {
        try (Socket s = open()) {
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        }
        awaitLog("idle");
        awaitConnections(0);
    }

    @Test
    void severalRequestsInOneWriteAreAllAnswered() throws Exception {
        ByteBuffer all = ByteBuffer.allocate(8 * 20);
        for (int i = 0; i < 20; i++) {
            all.put(FrameClients.request(FrameServer.MAX_RESPONSE));
        }
        try (Socket s = open()) {
            s.getOutputStream().write(all.array());
            DataInputStream in = new DataInputStream(s.getInputStream());
            for (int i = 0; i < 20; i++) {
                byte[] body = new byte[in.readInt()];
                in.readFully(body);
                assertThat(body).hasSize(FrameServer.MAX_RESPONSE);
            }
        }
    }

    @Test
    void connectionsAboveTheLimitAreRefused() throws Exception {
        startWith(new FrameServer.Limits(FAST.frameNanos(), FAST.writeNanos(),
                TimeUnit.SECONDS.toNanos(30), 3));
        List<Socket> held = new ArrayList<>();
        try {
            for (int i = 0; i < 3; i++) {
                held.add(open());
            }
            awaitConnections(3);
            try (Socket extra = open()) {
                assertThat(extra.getInputStream().read()).isEqualTo(-1);
            } catch (IOException _) {
                // a reset is also a refusal
            }
            assertThat(server.refused.get()).isEqualTo(1);
            assertThat(server.connections()).isEqualTo(3);
        } finally {
            for (Socket s : held) {
                s.close();
            }
        }
        awaitConnections(0);
    }

    @Test
    void closeEndsOpenConnectionsAndTheAcceptLoop() throws Exception {
        Socket s = open();
        awaitConnections(1);
        server.close();
        assertThat(s.getInputStream().read()).isEqualTo(-1);
        awaitConnections(0);
        s.close();
    }

    @Test
    void theSameFiveHostileClientsAreRemovedAsWithTheSelector() throws Exception {
        List<String> clientLog = new ArrayList<>();
        long worst = FrameClients.attack(address, 30, 15, clientLog::add);

        assertThat(worst).isNotNegative();
        assertThat(clientLog).singleElement().asString()
                .startsWith("honest: 30 clients, 15 answers each, all correct");
        assertThat(log).anyMatch(l -> l.contains("request length 2147483647"));
        assertThat(log).anyMatch(l -> l.contains("frame deadline"));
        assertThat(log).anyMatch(l -> l.endsWith("write deadline"));
        assertThat(log).anyMatch(l -> l.endsWith("idle"));
        awaitConnections(0);
    }
}
