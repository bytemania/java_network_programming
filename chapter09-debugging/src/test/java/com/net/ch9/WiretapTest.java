package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(20)
class WiretapTest {

    private final InetAddress loopback = InetAddress.getLoopbackAddress();
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final PrintStream log = new PrintStream(bytes, true, StandardCharsets.UTF_8);

    @Test
    void passesBothDirectionsOnAndPrintsThem() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 5, loopback);
             Wiretap tap = new Wiretap(listener.getLocalPort(), log)) {
            // Answers only when the client's end of stream has arrived
            Thread.ofVirtual().start(() -> answerAfterEnd(listener));
            try (Socket s = new Socket(loopback, tap.port())) {
                s.getOutputStream().write("tea".getBytes(StandardCharsets.US_ASCII));
                s.shutdownOutput();

                assertThat(s.getInputStream().readAllBytes()).asString().isEqualTo("TEA");
            }
        }

        assertThat(log()).containsSubsequence(
                "#1 --> 3 bytes", "74 65 61", "tea", "#1 --> end",
                "#1 <-- 3 bytes", "54 45 41", "TEA", "#1 <-- end");
    }

    @Test
    void closesTheClientIfTheServerIsNotThere() throws Exception {
        int port;
        try (ServerSocket closed = new ServerSocket(0, 1, loopback)) {
            port = closed.getLocalPort();
        }
        try (Wiretap tap = new Wiretap(port, log);
             Socket s = new Socket(loopback, tap.port())) {
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        }
        // The client is closed before the line is written, so wait for the line
        while (!log().endsWith("\n")) {
            Thread.sleep(10);
        }

        assertThat(log()).startsWith("#1 ").contains("refused");
    }

    private static void answerAfterEnd(ServerSocket listener) {
        try (Socket s = listener.accept()) {
            String question = new String(s.getInputStream().readAllBytes(),
                    StandardCharsets.US_ASCII);
            s.getOutputStream().write(question.toUpperCase().getBytes(StandardCharsets.US_ASCII));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private String log() {
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
