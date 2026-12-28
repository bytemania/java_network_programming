package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.EOFException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AsyncConnectionTest {

    private final Ed25519PrivateKeyParameters key = Login.newKey();
    private final ExecutorService workers = Executors.newFixedThreadPool(4);
    private AsyncServer server;
    private EventLoop client;

    @BeforeEach
    void start() throws IOException {
        server = new AsyncServer(1, workers, Map.of(Login.id(key), "alice"), 10_000);
        client = new EventLoop("client-loop", _ -> { });
    }

    @AfterEach
    void stop() throws Exception {
        server.stop(Duration.ofMillis(300));
        client.stop();
        workers.shutdownNow();
    }

    private AsyncConnection open() throws Exception {
        return AsyncConnection.open(client, server.address(), key, 5_000).get(5, TimeUnit.SECONDS);
    }

    private <T> T inLoop(Callable<T> task) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        client.execute(() -> {
            try {
                result.complete(task.call());
            } catch (Exception e) {
                result.completeExceptionally(e);
            }
        });
        return result.get(5, TimeUnit.SECONDS);
    }

    private static Throwable failure(CompletableFuture<?> f) {
        return org.assertj.core.api.Assertions.catchThrowableOfType(ExecutionException.class,
                () -> f.get(5, TimeUnit.SECONDS)).getCause();
    }

    @Test
    void openCompletesWhenTheConnectionIsLoggedIn() throws Exception {
        AsyncConnection c = open();
        assertThat(inLoop(c::usable)).isTrue();
        assertThat(new String(c.call(Frame.WHOAMI, new byte[0]).get(5, TimeUnit.SECONDS)
                .payload())).isEqualTo("alice");
    }

    @Test
    void callsAreNumberedFromOneAndAnswersCarryTheNumber() throws Exception {
        AsyncConnection c = open();
        assertThat(c.call(Frame.PING, new byte[0]).get(5, TimeUnit.SECONDS).id()).isEqualTo(1);
        assertThat(c.call(Frame.ECHO, new byte[] {4}).get(5, TimeUnit.SECONDS).id()).isEqualTo(2);
    }

    @Test
    void manyCallsAtOnceShareOneConnectionAndEachGetsItsOwnAnswer() throws Exception {
        AsyncConnection c = open();
        List<CompletableFuture<Frame>> calls = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            calls.add(c.call(Frame.ECHO, new byte[] {(byte) i}));
        }
        for (int i = 0; i < 200; i++) {
            assertThat(calls.get(i).get(5, TimeUnit.SECONDS).payload()).containsExactly(i);
        }
    }

    @Test
    void aFastCallOvertakesASlowOneOnTheSameConnection() throws Exception {
        AsyncConnection c = open();
        CompletableFuture<Frame> slow = c.call(Frame.WAIT, Service.millis(400));
        CompletableFuture<Frame> fast = c.call(Frame.PING, new byte[0]);
        assertThat(fast.get(5, TimeUnit.SECONDS).type()).isEqualTo(Frame.OK);
        assertThat(slow.isDone()).isFalse();
        assertThat(slow.get(5, TimeUnit.SECONDS).type()).isEqualTo(Frame.OK);
    }

    @Test
    void anUnknownKeyFailsTheOpenWithLoginRefused() throws Exception {
        var future = AsyncConnection.open(client, server.address(), Login.newKey(), 5_000);
        assertThat(failure(future)).isInstanceOf(IOException.class).hasMessage("login refused");
    }

    @Test
    void aServerThatIsNotThereFailsTheOpen() throws Exception {
        int port;
        try (ServerSocket free = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = free.getLocalPort();
        }
        var future = AsyncConnection.open(client,
                new InetSocketAddress(InetAddress.getLoopbackAddress(), port), key, 5_000);
        assertThat(failure(future)).isInstanceOf(IOException.class);
    }

    @Test
    void aServerThatNeverAnswersFailsTheOpenAfterTheTimeout() throws Exception {
        try (ServerSocket mute = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            long start = System.nanoTime();
            var future = AsyncConnection.open(client,
                    (InetSocketAddress) mute.getLocalSocketAddress(), key, 300);
            assertThat(failure(future)).isInstanceOf(TimeoutException.class)
                    .hasMessage("no login in time");
            assertThat((System.nanoTime() - start) / 1_000_000).isBetween(250L, 2_000L);
        }
    }

    @Test
    void aTimedOutCallFailsAndTheLateAnswerIsDroppedWithoutHarm() throws Exception {
        AsyncConnection c = AsyncConnection.open(client, server.address(), key, 200)
                .get(5, TimeUnit.SECONDS);
        CompletableFuture<Frame> slow = c.call(Frame.WAIT, Service.millis(500));
        assertThat(failure(slow)).isInstanceOf(TimeoutException.class).hasMessage("no answer");
        assertThat(inLoop(c::usable)).isFalse();         // nothing has come since the timeout
        Thread.sleep(500);                               // the late answer arrives, and is dropped
        assertThat(inLoop(c::usable)).isTrue();          // but it was proof of life
        assertThat(c.call(Frame.PING, new byte[0]).get(5, TimeUnit.SECONDS).type())
                .isEqualTo(Frame.OK);
        assertThat(slow.isCompletedExceptionally()).isTrue();
    }

    @Test
    void anAnswerWithoutARequestIsIgnored() throws Exception {
        try (ServerSocket fake = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread.ofVirtual().start(() -> {
                try (Socket s = fake.accept()) {
                    s.getOutputStream().write(new Frame(0, Frame.CHALLENGE, new byte[32])
                            .encode().array());
                    Frame.read(s.getInputStream());
                    s.getOutputStream().write(new Frame(0, Frame.OK, new byte[0]).encode().array());
                    Frame request = Frame.read(s.getInputStream());
                    s.getOutputStream().write(new Frame(99, Frame.OK, new byte[0]).encode().array());
                    s.getOutputStream().write(new Frame(request.id(), Frame.OK, new byte[] {7})
                            .encode().array());
                    Thread.sleep(500);
                } catch (Exception e) {
                    // the test ends
                }
            });
            AsyncConnection c = AsyncConnection.open(client,
                    (InetSocketAddress) fake.getLocalSocketAddress(), key, 5_000)
                    .get(5, TimeUnit.SECONDS);
            assertThat(c.call(Frame.PING, new byte[0]).get(5, TimeUnit.SECONDS).payload())
                    .containsExactly(7);
        }
    }

    @Test
    void closeFailsWhatIsStillWaitingAndLaterCalls() throws Exception {
        AsyncConnection c = open();
        CompletableFuture<Frame> pending = c.call(Frame.WAIT, Service.millis(2_000));
        Thread.sleep(50);
        c.close();
        assertThat(failure(pending)).isInstanceOf(EOFException.class)
                .hasMessage("closed by the server");           // no reason was given
        assertThat(failure(c.call(Frame.PING, new byte[0]))).isInstanceOf(EOFException.class)
                .hasMessage("connection closed");
        assertThat(inLoop(c::usable)).isFalse();
    }

    @Test
    void whenTheServerClosesPendingCallsFailToo() throws Exception {
        server.stop(Duration.ofMillis(1));
        // a new server with a short idle limit: the client is dropped while it waits
        AsyncServer shortLived = new AsyncServer(1, workers, Map.of(Login.id(key), "alice"), 200);
        try {
            AsyncConnection c = AsyncConnection.open(client, shortLived.address(), key, 5_000)
                    .get(5, TimeUnit.SECONDS);
            Thread.sleep(500);
            assertThat(inLoop(c::usable)).isFalse();
            assertThat(failure(c.call(Frame.PING, new byte[0]))).isInstanceOf(EOFException.class);
        } finally {
            shortLived.stop(Duration.ofMillis(300));
        }
    }
}
