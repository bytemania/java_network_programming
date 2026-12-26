package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.net.SocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class NioEchoServerTest {

    private static void awaitOpen(NioEchoServer server, int expected) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (server.open != expected && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        assertThat(server.open).isEqualTo(expected);
    }

    @Test
    void manyClientsGetTheirBytesBackOnOneThread() throws Exception {
        List<String> lines = new ArrayList<>();
        NioEchoServer.Result r = NioEchoServer.run(100, 100_000, lines::add);

        assertThat(r.correct()).isEqualTo(100);
        assertThat(r.loopThread()).isEqualTo("loop");
        assertThat(r.open()).isZero();
        assertThat(r.peak()).isGreaterThan(1);
        assertThat(r.events()).isGreaterThanOrEqualTo(r.selects());
        assertThat(lines).hasSize(3);
        assertThat(lines.getFirst()).startsWith("100 of 100 clients");
    }

    @Test
    void aHalfClosedClientStillGetsTheRestOfItsEcho() throws Exception {
        try (NioEchoServer server = new NioEchoServer()) {
            Thread.ofPlatform().daemon().start(server);
            // 1 MiB is far more than the 8 KiB buffer: the echo needs many rounds after the FIN
            assertThat(NioEchoServer.client(server.address(), 7, 1 << 20)).isTrue();
            awaitOpen(server, 0);
        }
    }

    @Test
    void aResetEndsOnlyThatConnection() throws Exception {
        try (NioEchoServer server = new NioEchoServer()) {
            Thread.ofPlatform().daemon().start(server);
            SocketAddress address = server.address();
            for (int i = 0; i < 5; i++) {
                Socket s = new Socket();
                s.connect(address);
                s.getOutputStream().write(new byte[100]);
                s.setSoLinger(true, 0);          // close sends a reset, not a FIN
                s.close();
            }
            assertThat(NioEchoServer.client(address, 1, 50_000)).isTrue();
            awaitOpen(server, 0);
        }
    }

    @Test
    void aClientThatNeverReadsDoesNotBlockTheOthers() throws Exception {
        try (NioEchoServer server = new NioEchoServer()) {
            Thread.ofPlatform().daemon().start(server);
            SocketAddress address = server.address();
            Socket stuck = new Socket();
            stuck.connect(address);
            AtomicBoolean finished = new AtomicBoolean();
            Thread writer = Thread.ofVirtual().start(() -> {
                try {
                    stuck.getOutputStream().write(new byte[32 << 20]);   // never read back
                    finished.set(true);
                } catch (java.io.IOException _) {
                    // closed below
                }
            });
            Thread.sleep(200);
            assertThat(NioEchoServer.client(address, 3, 200_000)).isTrue();
            assertThat(finished.get()).as("the writer is held back by back-pressure").isFalse();
            stuck.close();
            writer.join(5_000);
            awaitOpen(server, 0);
        }
    }

    @Test
    void closeStopsTheLoop() throws Exception {
        NioEchoServer server = new NioEchoServer();
        Thread loop = Thread.ofPlatform().daemon().start(server);
        Thread.sleep(50);
        server.close();
        loop.join(5_000);
        assertThat(loop.isAlive()).isFalse();
        assertThat(server.selector.isOpen()).isFalse();
    }
}
