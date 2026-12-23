package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.StandardSocketOptions;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class KeepAliveHeartbeatTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    @Test
    void keepAliveTimersAreAcceptedAndReadBack() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
                Socket s = new Socket()) {
            s.connect(new InetSocketAddress(LOOPBACK, listener.getLocalPort()), 2_000);

            assertThat(KeepAliveHeartbeat.keepAlive(s, 60, 5, 4)).isEqualTo(
                    "keep-alive on: idle 60 s, interval 5 s, count 4;"
                            + " a dead peer is found after 80 s");
            assertThat(s.getOption(StandardSocketOptions.SO_KEEPALIVE)).isTrue();
        }
    }

    @Test
    void heartbeatDeclaresAHungPeerDeadAfterThreeAnswers() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
                Socket s = new Socket()) {
            Thread.ofVirtual().start(() -> KeepAliveHeartbeat.hangAfterThree(listener, 5_000));
            s.connect(new InetSocketAddress(LOOPBACK, listener.getLocalPort()), 2_000);
            List<String> log = new ArrayList<>();

            int answered = KeepAliveHeartbeat.heartbeat(s, 50, 300, log::add);

            assertThat(answered).isEqualTo(3);
            assertThat(log).hasSize(4);
            assertThat(log.get(0)).endsWith("sent PING 1, got PONG 1");
            assertThat(log.get(2)).endsWith("sent PING 3, got PONG 3");
            assertThat(log.get(3)).contains("sent PING 4, no PONG within 300 ms")
                    .endsWith("peer declared dead, connection closed");
        }
    }

    @Test
    void keepAliveWouldNotHaveSeenTheHungPeer() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
                Socket s = new Socket()) {
            Thread.ofVirtual().start(() -> KeepAliveHeartbeat.hangAfterThree(listener, 5_000));
            s.connect(new InetSocketAddress(LOOPBACK, listener.getLocalPort()), 2_000);
            KeepAliveHeartbeat.keepAlive(s, 60, 5, 4);

            KeepAliveHeartbeat.heartbeat(s, 20, 200, line -> { });

            // the connection is still open at the TCP level: only the heartbeat noticed
            assertThat(s.isClosed()).isFalse();
            assertThat(s.isConnected()).isTrue();
        }
    }
}
