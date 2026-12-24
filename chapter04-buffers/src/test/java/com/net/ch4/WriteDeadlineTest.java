package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class WriteDeadlineTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    @Test
    void showsWholeSecondsAndOtherDurationsInMilliseconds() {
        assertThat(WriteDeadline.show(Duration.ofSeconds(2))).isEqualTo("2 s");
        assertThat(WriteDeadline.show(Duration.ofMillis(300))).isEqualTo("300 ms");
        assertThat(WriteDeadline.show(Duration.ofMillis(1500))).isEqualTo("1500 ms");
    }

    @Test
    void aPeerThatNeverReadsGetsTheSocketClosedAtTheDeadline() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
                Socket attacker = new Socket(LOOPBACK, listener.getLocalPort());
                Socket server = listener.accept()) {
            long start = System.nanoTime();

            assertThatThrownBy(() -> WriteDeadline.writeWithDeadline(server,
                    new byte[64 * 1024 * 1024], Duration.ofMillis(300)))
                    .isInstanceOf(IOException.class)
                    .hasMessageStartingWith("write deadline of 300 ms passed after ");

            long ms = (System.nanoTime() - start) / 1_000_000;
            assertThat(ms).isBetween(250L, 3_000L);
            assertThat(server.isClosed()).isTrue();
            assertThat(attacker.isClosed()).isFalse();
        }
    }

    @Test
    void aWriteThatFitsInTheBuffersCompletesAndTheAlarmIsCancelled() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
                Socket client = new Socket(LOOPBACK, listener.getLocalPort());
                Socket server = listener.accept()) {

            assertThat(client.isConnected()).isTrue();
            long sent = WriteDeadline.writeWithDeadline(server, new byte[10_000],
                    Duration.ofMillis(200));
            Thread.sleep(400);                       // past the deadline: no late close

            assertThat(sent).isEqualTo(10_000);
            assertThat(server.isClosed()).isFalse();
        }
    }

    @Test
    void aSlowReaderThatKeepsEveryWriteMovingIsStoppedAsWell() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
                Socket client = new Socket(LOOPBACK, listener.getLocalPort());
                Socket server = listener.accept()) {
            Thread.ofVirtual().start(() -> {         // 4 KiB every 20 ms: never stalls
                try {
                    InputStream in = client.getInputStream();
                    byte[] chunk = new byte[4096];
                    while (in.read(chunk) >= 0) {
                        Thread.sleep(20);
                    }
                } catch (IOException | InterruptedException ignored) {
                    // the server side was closed
                }
            });

            assertThatThrownBy(() -> WriteDeadline.writeWithDeadline(server,
                    new byte[32 * 1024 * 1024], Duration.ofMillis(500)))
                    .hasMessageContaining("write deadline of 500 ms passed after");
            assertThat(server.isClosed()).isTrue();
        }
    }

    @Test
    void anErrorThatIsNotTheDeadlineIsPassedOnUnchanged() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
                Socket client = new Socket(LOOPBACK, listener.getLocalPort());
                Socket server = listener.accept()) {
            server.shutdownOutput();
            assertThat(client.isConnected()).isTrue();

            assertThatThrownBy(() -> WriteDeadline.writeWithDeadline(server, new byte[10],
                    Duration.ofSeconds(5)))
                    .isInstanceOf(IOException.class)
                    .hasMessageNotContaining("write deadline");
            assertThat(server.isClosed()).isFalse();
        }
    }
}
