package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests TurnLoop. The book's program TurnLoopTest is a measurement, not a JUnit test. */
@Timeout(20)
class TurnLoopTurnsTest {

    private static Socket connect(TurnLoop server) throws IOException {
        InetSocketAddress address = (InetSocketAddress) server.listener.getLocalAddress();
        Socket s = new Socket(address.getAddress(), address.getPort());
        s.setTcpNoDelay(true);
        s.setSoTimeout(5_000);
        return s;
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aBlockThatEndsWithAQuestionMarkGetsOneByteBack(boolean untilEmpty)
            throws IOException {
        TurnLoop server = new TurnLoop(untilEmpty);
        try (var _ = server.listener; Socket s = connect(server)) {
            for (int i = 0; i < 20; i++) {
                s.getOutputStream().write('?');
                assertThat(s.getInputStream().read()).isEqualTo('!');
            }
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void otherBytesGetNoAnswer(boolean untilEmpty) throws IOException {
        TurnLoop server = new TurnLoop(untilEmpty);
        try (var _ = server.listener; Socket s = connect(server)) {
            s.getOutputStream().write(new byte[] {1, 2, 3});
            s.setSoTimeout(300);
            assertThatThrownBy(() -> s.getInputStream().read())
                    .isInstanceOf(SocketTimeoutException.class);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theConnectionIsClosedWhenTheClientEndsItsSide(boolean untilEmpty)
            throws IOException {
        TurnLoop server = new TurnLoop(untilEmpty);
        try (var _ = server.listener; Socket s = connect(server)) {
            s.shutdownOutput();
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        }
    }

    /** Only the fair loop promises this; with "until empty" the wait is a matter of luck. */
    @Test
    void aClientThatNeverStopsDoesNotKeepTheLoopForItself() throws IOException {
        TurnLoop server = new TurnLoop(false);
        try (var _ = server.listener;
                Socket polite = connect(server);
                Socket greedy = connect(server)) {
            Thread.ofPlatform().daemon().start(() -> flood(greedy));
            for (int i = 0; i < 100; i++) {
                polite.getOutputStream().write('?');
                assertThat(polite.getInputStream().read()).isEqualTo('!');
            }
        }
    }

    private static void flood(Socket greedy) {
        try {
            while (true) {
                greedy.getOutputStream().write(new byte[256 * 1024]);
            }
        } catch (IOException e) {
            // the test is over
        }
    }
}
