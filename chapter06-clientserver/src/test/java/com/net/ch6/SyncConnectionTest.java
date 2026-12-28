package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.EOFException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ProtocolException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SyncConnectionTest {

    private final Ed25519PrivateKeyParameters key = Login.newKey();
    private final Map<String, String> users = Map.of(Login.id(key), "alice");
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();

    @AfterEach
    void close() {
        threads.shutdownNow();
    }

    @Test
    void logsInAndCallsOneAtATime() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        try (SyncConnection c = new SyncConnection(server.address(), key, 5_000)) {
            Frame who = c.call(Frame.WHOAMI, new byte[0]);
            assertThat(who.id()).isEqualTo(1);
            assertThat(new String(who.payload())).isEqualTo("alice");
            assertThat(c.call(Frame.ECHO, new byte[]{7}).id()).isEqualTo(2);
            assertThat(c.usable()).isTrue();
        }
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void aFailedAnswerIsStillAnAnswerAndTheConnectionStaysUsable() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        try (SyncConnection c = new SyncConnection(server.address(), key, 5_000)) {
            assertThat(c.call((byte) 99, new byte[0]).type()).isEqualTo(Frame.FAILED);
            assertThat(c.usable()).isTrue();
        }
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void aTimeoutLeavesTheConnectionBrokenForGood() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        try (SyncConnection c = new SyncConnection(server.address(), key, 150)) {
            assertThatThrownBy(() -> c.call(Frame.WAIT, Service.millis(600)))
                    .isInstanceOf(SocketTimeoutException.class);
            assertThat(c.usable()).isFalse();
            Thread.sleep(700);                  // the late answer is now waiting in the socket
            assertThatThrownBy(() -> c.call(Frame.PING, new byte[0]))
                    .isInstanceOf(IOException.class).hasMessage("this connection is broken");
        }
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void anAnswerWithAnotherNumberIsDetectedAndBreaksTheConnection() throws Exception {
        try (ServerSocket fake = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            threads.submit(() -> {
                try (Socket s = fake.accept()) {
                    s.getOutputStream().write(new Frame(0, Frame.CHALLENGE, new byte[32])
                            .encode().array());
                    Frame.read(s.getInputStream());
                    s.getOutputStream().write(new Frame(0, Frame.OK, new byte[0]).encode().array());
                    Frame request = Frame.read(s.getInputStream());
                    s.getOutputStream().write(new Frame(request.id() + 5, Frame.OK, new byte[0])
                            .encode().array());
                    Thread.sleep(500);
                }
                return null;
            });
            var address = (InetSocketAddress) fake.getLocalSocketAddress();
            try (SyncConnection c = new SyncConnection(address, key, 2_000)) {
                assertThatThrownBy(() -> c.call(Frame.PING, new byte[0]))
                        .isInstanceOf(ProtocolException.class)
                        .hasMessage("answer to request 6 instead of 1");
                assertThat(c.usable()).isFalse();
            }
        }
    }

    @Test
    void aBusyServerIsReportedInsteadOfALogin() throws Exception {
        Executor refusing = _ -> {
            throw new RejectedExecutionException("full");
        };
        SyncServer server = new SyncServer(refusing, users, 5_000);
        assertThatThrownBy(() -> new SyncConnection(server.address(), key, 2_000))
                .isInstanceOf(IOException.class).hasMessage("server is busy");
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void anUnknownKeyIsRefusedAtTheLogin() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        assertThatThrownBy(() -> new SyncConnection(server.address(), Login.newKey(), 2_000))
                .isInstanceOf(IOException.class).hasMessage("login refused");
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void aServerThatClosesIsReportedAsClosed() throws Exception {
        SyncServer server = new SyncServer(threads, users, 150);
        try (SyncConnection c = new SyncConnection(server.address(), key, 5_000)) {
            Thread.sleep(400);                  // longer than the idle limit of the server
            assertThatThrownBy(() -> c.call(Frame.PING, new byte[0]))
                    .isInstanceOfAny(EOFException.class, java.net.SocketException.class);
            assertThat(c.usable()).isFalse();
        }
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void pingShowsWhetherTheServerIsThereAndRestoresTheTimeout() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        try (SyncConnection c = new SyncConnection(server.address(), key, 2_000)) {
            assertThat(c.ping(50)).isTrue();
            // the timeout of 2 s is back: a call of 300 ms must not time out
            assertThat(c.call(Frame.WAIT, Service.millis(300)).type()).isEqualTo(Frame.OK);
            assertThat(server.stop(Duration.ofSeconds(1))).isZero();
            assertThat(c.ping(200)).isFalse();
            assertThat(c.usable()).isFalse();
        }
    }

    @Test
    void connectionsKnowTheirAge() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        long before = System.nanoTime();
        try (SyncConnection c = new SyncConnection(server.address(), key, 2_000)) {
            assertThat(c.created).isBetween(before, System.nanoTime());
        }
        server.stop(Duration.ofSeconds(1));
    }
}
