package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FrameServerTest {

    // short deadlines so the tests do not take seconds; the sweep runs every 100 ms
    private static final FrameServer.Limits FAST = new FrameServer.Limits(
            TimeUnit.MILLISECONDS.toNanos(300), TimeUnit.MILLISECONDS.toNanos(600),
            TimeUnit.MILLISECONDS.toNanos(800), 1_000);

    private final List<String> log = new CopyOnWriteArrayList<>();
    private FrameServer server;
    private SocketAddress address;

    @BeforeEach
    void start() throws Exception {
        startWith(FAST);
    }

    private void startWith(FrameServer.Limits limits) throws Exception {
        if (server != null) {
            server.close();
        }
        server = new FrameServer(limits, log::add);
        address = server.address();
        Thread.ofPlatform().daemon().name("frame-loop").start(server);
    }

    @AfterEach
    void stop() throws IOException {
        server.close();
    }

    private Socket open() throws IOException {
        Socket s = new Socket();
        s.connect(address);
        s.setSoTimeout(5_000);
        return s;
    }

    private static byte[] request(int n) {
        return ByteBuffer.allocate(8).putInt(4).putInt(n).array();
    }

    /** Each write ends one frame and starts the next, so half a frame is always waiting. */
    @Test
    void theFrameDeadlineStartsAgainWithEachFrame() throws Exception {
        try (Socket s = open()) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            byte[] frame = request(1);
            s.getOutputStream().write(frame, 0, 4);
            for (int i = 0; i < 6; i++) {                    // 600 ms, twice the deadline
                Thread.sleep(100);
                byte[] next = new byte[frame.length];
                System.arraycopy(frame, 4, next, 0, 4);
                System.arraycopy(frame, 0, next, 4, 4);
                s.getOutputStream().write(next);
                assertThat(in.readNBytes(5)).hasSize(5);
            }
        }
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
        while (server.connections != expected && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertThat(server.connections).isEqualTo(expected);
    }

    private static int mostQueuedKiB(String line) {
        String tail = line.substring(line.indexOf("most queued: ") + "most queued: ".length());
        return Integer.parseInt(tail.substring(0, tail.indexOf(' ')));
    }

    @Test
    void honestClientsGetExactAnswers() throws Exception {
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                int seed = i;
                results.add(pool.submit(() -> honest(seed)));
            }
            for (Future<Boolean> f : results) {
                assertThat(f.get()).isTrue();
            }
        }
        awaitConnections(0);
        assertThat(server.requests).isEqualTo(50L * 20);
        assertThat(log).isEmpty();               // an ordinary close is not logged
    }

    private boolean honest(int seed) throws Exception {
        java.util.Random random = new java.util.Random(seed);
        try (Socket s = open()) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            for (int i = 0; i < 20; i++) {
                int n = random.nextInt(FrameServer.MAX_RESPONSE + 1);
                s.getOutputStream().write(request(n));
                byte[] answer = new byte[in.readInt()];
                in.readFully(answer);
                if (!Arrays.equals(answer, new byte[n])) {
                    return false;
                }
            }
        }
        return true;
    }

    @Test
    void aHugeLengthIsRefusedBeforeAnyMemoryIsAllocated() throws Exception {
        try (Socket s = open()) {
            s.getOutputStream().write(new byte[] {0x7f, -1, -1, -1});
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        }
        assertThat(awaitLog("request length 2147483647")).contains("most queued: 0 KiB");
        awaitConnections(0);
    }

    @Test
    void onlyLengthFourIsAValidRequest() throws Exception {
        try (Socket s = open()) {
            s.getOutputStream().write(new byte[] {0, 0, 0, 8, 0, 0, 0, 1});
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        }
        awaitLog("request length 8");
    }

    @Test
    void anAnswerLargerThanTheLimitIsRefused() throws Exception {
        try (Socket s = open()) {
            s.getOutputStream().write(request(FrameServer.MAX_RESPONSE + 1));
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
    void aClientThatSendsOneByteAtATimeDoesNotExtendTheDeadline() throws Exception {
        try (Socket s = open()) {
            byte[] bytes = request(10);
            boolean closedEarly = false;
            for (byte b : bytes) {               // 8 bytes, 150 ms apart: 1.2 s in all
                try {
                    s.getOutputStream().write(b);
                    s.getOutputStream().flush();
                } catch (IOException _) {
                    closedEarly = true;
                    break;
                }
                Thread.sleep(150);
            }
            assertThat(closedEarly || awaitLogQuietly("frame deadline")).isTrue();
        }
    }

    private boolean awaitLogQuietly(String fragment) throws Exception {
        try {
            awaitLog(fragment);
            return true;
        } catch (AssertionError _) {
            return false;
        }
    }

    @Test
    void aClientThatNeverReadsHitsTheWriteDeadlineWithBoundedQueue() throws Exception {
        Socket s = open();
        Thread writer = Thread.ofVirtual().start(() -> {
            try {
                while (true) {
                    s.getOutputStream().write(request(FrameServer.MAX_RESPONSE));
                }
            } catch (IOException _) {
                // the server closed the connection
            }
        });
        String line = awaitLog("write deadline");
        s.close();
        writer.join(5_000);
        // the limit is the high-water mark plus one answer, since the check follows queueing
        int bound = (FrameServer.HIGH_WATER + 4 + FrameServer.MAX_RESPONSE) / 1024;
        assertThat(mostQueuedKiB(line)).isLessThanOrEqualTo(bound);
        assertThat(mostQueuedKiB(line)).isGreaterThan(FrameServer.HIGH_WATER / 1024 - 1);
        awaitConnections(0);
    }

    @Test
    void aSilentConnectionIsClosedAsIdle() throws Exception {
        try (Socket s = open()) {
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        }
        assertThat(awaitLog("idle")).contains("closed, idle");
        awaitConnections(0);
    }

    @Test
    void requestsWaitingInOurOwnBufferAreDecodedAfterThePause() throws Exception {
        // 20 requests in one write: the server pauses after about four answers and the
        // rest sit in its buffer, where the selector cannot see them.
        ByteBuffer all = ByteBuffer.allocate(8 * 20);
        for (int i = 0; i < 20; i++) {
            all.put(request(FrameServer.MAX_RESPONSE));
        }
        try (Socket s = open()) {
            s.getOutputStream().write(all.array());
            Thread.sleep(200);                   // let the server fill up and pause
            DataInputStream in = new DataInputStream(s.getInputStream());
            for (int i = 0; i < 20; i++) {
                byte[] answer = new byte[in.readInt()];
                in.readFully(answer);
                assertThat(answer).hasSize(FrameServer.MAX_RESPONSE);
            }
        }
        assertThat(server.requests).isEqualTo(20);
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
            assertThat(server.refused).isEqualTo(1);
            assertThat(server.connections).isEqualTo(3);
        } finally {
            for (Socket s : held) {
                s.close();
            }
        }
        awaitConnections(0);
    }

    @Test
    void defaultsMatchTheBook() {
        assertThat(FrameServer.Limits.DEFAULT.frameNanos()).isEqualTo(TimeUnit.SECONDS.toNanos(1));
        assertThat(FrameServer.Limits.DEFAULT.writeNanos()).isEqualTo(TimeUnit.SECONDS.toNanos(2));
        assertThat(FrameServer.Limits.DEFAULT.idleNanos()).isEqualTo(TimeUnit.SECONDS.toNanos(3));
        assertThat(FrameServer.Limits.DEFAULT.maxConnections()).isEqualTo(1_000);
    }
}
