package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import org.junit.jupiter.api.Test;

class ResetCasesTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    @Test
    void reportListsEachReadUntilEndOfStream() {
        assertThat(ResetCases.report("x", new ByteArrayInputStream(new byte[5])))
                .isEqualTo("x -> read 5 -1");
    }

    @Test
    void reportShowsTheExceptionOfAFailingRead() {
        InputStream failing = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("boom");
            }
        };
        assertThat(ResetCases.report("x", failing)).isEqualTo("x -> read IOException: boom");
    }

    @Test
    void plainCloseGivesEndOfStream() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            assertThat(ResetCases.close(listener, at(listener)).trim())
                    .endsWith("read -1");
        }
    }

    @Test
    void lingerZeroGivesAReset() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            assertThat(ResetCases.lingerZero(listener, at(listener)))
                    .containsIgnoringCase("reset");
        }
    }

    @Test
    void closeWithUnreadDataGivesAResetWithoutAnyData() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            assertThat(ResetCases.closeWithUnreadData(listener, at(listener)))
                    .endsWith("-> read SocketException: Connection reset");
        }
    }

    @Test
    void firstWriteToAClosedPeerSucceedsAndALaterOneFails() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            assertThat(ResetCases.writeToClosedPeer(listener, at(listener)))
                    .startsWith("4. write 1 to a closed peer: ok")
                    .containsPattern("write [23] to a closed peer: SocketException");
        }
    }

    private static InetSocketAddress at(ServerSocket listener) {
        return new InetSocketAddress(LOOPBACK, listener.getLocalPort());
    }
}
