package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.Test;

class DeadlineTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    @Test
    void perReadTimeoutNeverFiresAgainstASlowSender() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Thread.ofVirtual().start(() -> Deadline.drip(listener, 50));
            try (Socket s = connect(listener)) {
                s.setSoTimeout(300);                       // each byte arrives within 50 ms
                long start = System.nanoTime();
                byte[] m = s.getInputStream().readNBytes(Deadline.MESSAGE);
                long ms = (System.nanoTime() - start) / 1_000_000;

                assertThat(m).hasSize(Deadline.MESSAGE);
                assertThat(ms).isGreaterThan(300);         // longer than one timeout
            }
        }
    }

    @Test
    void deadlineStopsASlowSenderAtTheBudget() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Thread.ofVirtual().start(() -> Deadline.drip(listener, 100));   // 1 s in all
            try (Socket s = connect(listener)) {
                long start = System.nanoTime();
                assertThatThrownBy(() -> Deadline.readWithDeadline(s, Deadline.MESSAGE, 400))
                        .isInstanceOf(SocketTimeoutException.class);
                long ms = (System.nanoTime() - start) / 1_000_000;
                assertThat(ms).isBetween(350L, 800L);
            }
        }
    }

    @Test
    void deadlineLongEnoughReturnsTheWholeMessage() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Thread.ofVirtual().start(() -> Deadline.drip(listener, 20));
            try (Socket s = connect(listener)) {
                assertThat(Deadline.readWithDeadline(s, Deadline.MESSAGE, 5_000))
                        .hasSize(Deadline.MESSAGE)
                        .containsOnly((byte) 'x');
            }
        }
    }

    @Test
    void endOfStreamBeforeTheMessageIsCompleteFails() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Thread.ofVirtual().start(() -> {
                try (Socket c = listener.accept()) {
                    c.getOutputStream().write(new byte[3]);
                } catch (Exception ignored) {
                    // the test side reports the failure
                }
            });
            try (Socket s = connect(listener)) {
                assertThatThrownBy(() -> Deadline.readWithDeadline(s, 10, 2_000))
                        .hasMessage("end of stream after 3 bytes");
            }
        }
    }

    private static Socket connect(ServerSocket listener) throws Exception {
        Socket s = new Socket();
        s.connect(new InetSocketAddress(LOOPBACK, listener.getLocalPort()), 2_000);
        return s;
    }
}
