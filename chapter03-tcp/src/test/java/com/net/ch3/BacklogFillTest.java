package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import org.junit.jupiter.api.Test;

class BacklogFillTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    @Test
    void connectsCompleteUpToTheBacklogThenTheNextOneTimesOut() throws Exception {
        int backlog = 4;
        try (ServerSocket listener = new ServerSocket(0, backlog, LOOPBACK)) {
            InetSocketAddress at = new InetSocketAddress(LOOPBACK, listener.getLocalPort());
            BacklogFill.Fill fill = BacklogFill.fill(at, 300);
            try {
                // macOS completes exactly backlog connects, Linux one more
                assertThat(fill.completed()).isBetween(backlog, backlog + 1);
                assertThat(fill.outcome()).startsWith("SocketTimeoutException after");
            } finally {
                for (Socket s : fill.clients()) {
                    s.close();
                }
            }
        }
    }

    @Test
    void acceptingOneConnectionMakesRoomForAnother() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 1, LOOPBACK)) {
            InetSocketAddress at = new InetSocketAddress(LOOPBACK, listener.getLocalPort());
            BacklogFill.Fill fill = BacklogFill.fill(at, 300);
            try {
                listener.accept().close();
                try (Socket s = new Socket()) {
                    s.connect(at, 1_000);
                    assertThat(s.isConnected()).isTrue();
                }
            } finally {
                for (Socket s : fill.clients()) {
                    s.close();
                }
            }
        }
    }
}
