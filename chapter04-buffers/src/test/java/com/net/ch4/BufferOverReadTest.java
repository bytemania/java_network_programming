package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BufferOverReadTest {

    private static boolean allZero(byte[] bytes) {
        for (byte b : bytes) {
            if (b != 0) {
                return false;
            }
        }
        return true;
    }

    @Test
    void theVulnerableServerEchoesAlicesPasswordBack() throws Exception {
        List<String> log = new ArrayList<>();

        String reply = BufferOverRead.exchange(false, new BufferOverRead.Pool(), log::add);

        // "hi" overwrote the first two bytes of the old payload; the rest is Alice's record
        assertThat(reply).hasSize(40)
                .startsWith("hier=alice;password=correct horse")
                .endsWith(".......");
        assertThat(log).containsExactly(
                "  echo reply: \"hier=alice;password=correct horse.......\"");
    }

    @Test
    void theFixedServerRejectsTheLyingRequestAndAnswersNothing() throws Exception {
        List<String> log = new ArrayList<>();

        String reply = BufferOverRead.exchange(true, new BufferOverRead.Pool(), log::add);

        assertThat(reply).isEmpty();
        assertThat(log).containsExactly(
                "  rejected: claimed 40 bytes, record holds 2",
                "  echo reply: \"\"");
    }

    @Test
    void theFixedServerLeavesNothingInThePoolEvenAfterARejection() throws Exception {
        BufferOverRead.Pool pool = new BufferOverRead.Pool();

        BufferOverRead.exchange(true, pool, s -> { });

        assertThat(allZero(pool.buffer().array())).isTrue();
    }

    @Test
    void theVulnerableServerLeavesAlicesRecordInThePool() throws Exception {
        BufferOverRead.Pool pool = new BufferOverRead.Pool();

        BufferOverRead.exchange(false, pool, s -> { });

        assertThat(new String(pool.buffer().array(), 0, 40,
                java.nio.charset.StandardCharsets.US_ASCII)).contains("password=correct horse");
    }

    @Test
    void theFixedServerRefusesARecordLengthThatCannotBeRight() throws Exception {
        for (int length : new int[] {0, 2, 1025, 65_535}) {
            java.net.InetAddress lo = java.net.InetAddress.getLoopbackAddress();
            List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
            try (java.net.ServerSocket listener = new java.net.ServerSocket(0, 50, lo)) {
                Thread server = Thread.ofVirtual().start(() -> BufferOverRead.serve(
                        listener, true, new BufferOverRead.Pool(), log::add));
                for (int i = 0; i < 2; i++) {                // it serves two connections
                    try (java.net.Socket s = new java.net.Socket(lo,
                            listener.getLocalPort())) {
                        s.getOutputStream().write(new byte[] {(byte) (length >> 8),
                                (byte) length});
                        assertThat(s.getInputStream().read()).isEqualTo(-1);
                    }
                }
                server.join();
            }
            String line = "  server: java.net.ProtocolException: record length " + length;
            assertThat(log).containsExactly(line, line);
        }
    }

    @Test
    void anHonestEchoIsAnsweredByBothServers() throws Exception {
        // claimed == payload length: the fix must not break the normal case
        for (boolean fixed : new boolean[] {false, true}) {
            java.net.InetAddress lo = java.net.InetAddress.getLoopbackAddress();
            try (java.net.ServerSocket listener = new java.net.ServerSocket(0, 50, lo)) {
                BufferOverRead.Pool pool = new BufferOverRead.Pool();
                Thread server = Thread.ofVirtual().start(() ->
                        BufferOverRead.serve(listener, fixed, pool, s -> { }));
                BufferOverRead.send(listener, BufferOverRead.LOGIN, "x", 0, s -> { });

                String reply = BufferOverRead.send(listener, BufferOverRead.ECHO, "hello", 0,
                        s -> { });

                server.join();
                assertThat(reply).isEqualTo("hello");
            }
        }
    }
}
