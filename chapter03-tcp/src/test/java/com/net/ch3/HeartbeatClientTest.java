package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class HeartbeatClientTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();
    private static final long INTERVAL_NS = TimeUnit.MILLISECONDS.toNanos(100);
    private static final int TIMEOUT_MS = 400;

    private final List<String> log = new CopyOnWriteArrayList<>();

    private static InetSocketAddress at(ServerSocket listener) {
        return new InetSocketAddress(LOOPBACK, listener.getLocalPort());
    }

    private HeartbeatClient client(ServerSocket listener) throws IOException {
        return new HeartbeatClient(at(listener), INTERVAL_NS, TIMEOUT_MS, log::add);
    }

    private boolean logged(String text) {
        return log.stream().anyMatch(l -> l.contains(text));
    }

    private static void awaitTrue(java.util.function.BooleanSupplier condition)
            throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
            Thread.sleep(20);
        }
    }

    @Test
    void talksToTheHeartbeatServerAndSendsPingsWhenIdle() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Thread.ofVirtual().start(() -> {
                try {
                    HeartbeatServer.serve(listener.accept(), 2_000);
                } catch (IOException ignored) {
                    // listener closed
                }
            });
            try (HeartbeatClient c = client(listener)) {
                assertThat(c.request("HELLO 1")).isEqualTo("ECHO HELLO 1");
                awaitTrue(() -> logged("<- PONG"));          // idle: only PINGs flow
                assertThat(logged("-> PING")).isTrue();
                assertThat(logged("<- PONG")).isTrue();
                assertThat(c.request("BYE")).isEqualTo("BYE");
            }
            assertThat(log.getFirst()).contains("connected from port");
        }
    }

    @Test
    void aBusyConnectionSendsNoPing() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Thread.ofVirtual().start(() -> {
                try {
                    HeartbeatServer.serve(listener.accept(), 2_000);
                } catch (IOException ignored) {
                    // listener closed
                }
            });
            try (HeartbeatClient c = client(listener)) {
                for (int i = 0; i < 8; i++) {                // 8 x 50 ms, under the 100 ms interval
                    c.request("HELLO " + i);
                    Thread.sleep(40);
                }
                assertThat(logged("-> PING")).isFalse();
            }
        }
    }

    @Test
    void aServerThatStopsAnsweringIsDeclaredDead() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Thread.ofVirtual().start(() -> {
                try {
                    Socket peer = listener.accept();          // accepts, never answers
                    Thread.sleep(5_000);
                    peer.close();
                } catch (IOException | InterruptedException ignored) {
                    // test over
                }
            });
            try (HeartbeatClient c = client(listener)) {
                awaitTrue(() -> logged("server declared dead"));
                assertThat(c.isOpen()).isFalse();

                assertThat(c.isOpen()).isFalse();
                assertThat(logged("nothing received for 400 ms: server declared dead"))
                        .isTrue();
                assertThat(logged("-> PING")).isTrue();       // the writes still succeeded
            }
        }
    }

    @Test
    void aServerThatClosesIsReportedOnce() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Thread.ofVirtual().start(() -> {
                try {
                    listener.accept().close();
                } catch (IOException ignored) {
                    // listener closed
                }
            });
            try (HeartbeatClient c = client(listener)) {
                awaitTrue(() -> logged("connection lost"));
                assertThat(c.isOpen()).isFalse();

                assertThat(log.stream().filter(l -> l.contains("connection lost")))
                        .hasSize(1);
                assertThat(logged("connection lost: server closed the connection")
                        || logged("connection lost: Connection reset")).isTrue();
            }
        }
    }

    @Test
    void requestWithoutAReplyTimesOut() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Thread.ofVirtual().start(() -> {
                try {
                    Socket peer = listener.accept();
                    Thread.sleep(5_000);
                    peer.close();
                } catch (IOException | InterruptedException ignored) {
                    // test over
                }
            });
            try (HeartbeatClient c = new HeartbeatClient(at(listener), INTERVAL_NS,
                    5_000, log::add)) {
                assertThatThrownBy(() -> c.request("HELLO 1"))
                        .isInstanceOf(SocketTimeoutException.class);
            }
        }
    }

    @Test
    void connectToAClosedPortFails() throws Exception {
        int port;
        try (ServerSocket s = new ServerSocket(0, 1, LOOPBACK)) {
            port = s.getLocalPort();
        }
        assertThatThrownBy(() -> new HeartbeatClient(new InetSocketAddress(LOOPBACK, port),
                INTERVAL_NS, TIMEOUT_MS, log::add)).isInstanceOf(IOException.class);
    }
}
