package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SyncServerTest {

    private final Ed25519PrivateKeyParameters key = Login.newKey();
    private final Map<String, String> users = Map.of(Login.id(key), "alice");
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();

    @AfterEach
    void close() {
        threads.shutdownNow();
    }

    private Socket connect(SyncServer server) throws IOException {
        Socket s = new Socket(server.address().getAddress(), server.address().getPort());
        s.setSoTimeout(5_000);
        return s;
    }

    private Socket login(SyncServer server) throws IOException {
        Socket s = connect(server);
        Frame challenge = Frame.read(s.getInputStream());
        send(s, new Frame(0, Frame.LOGIN, Login.answer(key, challenge.payload())));
        assertThat(Frame.read(s.getInputStream()).type()).isEqualTo(Frame.OK);
        return s;
    }

    private static void send(Socket s, Frame f) throws IOException {
        s.getOutputStream().write(f.encode().array());
    }

    private static Frame call(Socket s, Frame f) throws IOException {
        send(s, f);
        return Frame.read(s.getInputStream());
    }

    @Test
    void speaksFirstWithAChallengeOfNumberZero() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        try (Socket s = connect(server)) {
            Frame f = Frame.read(s.getInputStream());
            assertThat(f.id()).isZero();
            assertThat(f.type()).isEqualTo(Frame.CHALLENGE);
            assertThat(f.payload()).hasSize(32);
        }
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void aLoggedInClientGetsAnswersWithTheNumbersOfItsRequests() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        try (Socket s = login(server)) {
            Frame who = call(s, new Frame(7, Frame.WHOAMI, new byte[0]));
            assertThat(who.id()).isEqualTo(7);
            assertThat(new String(who.payload())).isEqualTo("alice");
            assertThat(call(s, new Frame(8, Frame.ECHO, new byte[]{1, 2})).payload())
                    .containsExactly(1, 2);
            assertThat(call(s, new Frame(9, (byte) 99, new byte[0])).type())
                    .isEqualTo(Frame.FAILED);
            assertThat(call(s, new Frame(10, Frame.PING, new byte[0])).type())
                    .isEqualTo(Frame.OK);   // the connection goes on after FAILED
        }
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void anUnknownKeyIsAnsweredFailedAndTheConnectionIsClosed() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        try (Socket s = connect(server)) {
            Frame challenge = Frame.read(s.getInputStream());
            send(s, new Frame(0, Frame.LOGIN, Login.answer(Login.newKey(), challenge.payload())));
            assertThat(Frame.read(s.getInputStream()).type()).isEqualTo(Frame.FAILED);
            assertThat(Frame.read(s.getInputStream())).isNull();
        }
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void aFrameThatIsNotALoginIsFailed() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        try (Socket s = connect(server)) {
            Frame.read(s.getInputStream());
            send(s, new Frame(0, Frame.PING, new byte[0]));
            assertThat(Frame.read(s.getInputStream()).type()).isEqualTo(Frame.FAILED);
        }
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void aBrokenFrameClosesTheConnectionWithoutAnAnswer() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        try (Socket s = login(server)) {
            s.getOutputStream().write(ByteBuffer.allocate(4).putInt(1_000_000).array());
            assertThat(closedWithin(s)).isTrue();
        }
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void aClientThatSaysNothingIsDroppedAfterTheIdleLimit() throws Exception {
        SyncServer server = new SyncServer(threads, users, 200);
        try (Socket s = login(server)) {
            long start = System.nanoTime();
            assertThat(closedWithin(s)).isTrue();
            assertThat((System.nanoTime() - start) / 1_000_000).isBetween(150L, 3_000L);
        }
        server.stop(Duration.ofSeconds(1));
    }

    private static boolean closedWithin(Socket s) throws IOException {
        try {
            return s.getInputStream().read() == -1;
        } catch (SocketException e) {
            return true;                        // reset: closed with unread data
        }
    }

    @Test
    void aRejectedConnectionGetsBusyWithNumberZeroInsteadOfTheChallenge() throws Exception {
        Executor refusing = _ -> {
            throw new RejectedExecutionException("full");
        };
        SyncServer server = new SyncServer(refusing, users, 5_000);
        try (Socket s = connect(server)) {
            Frame f = Frame.read(s.getInputStream());
            assertThat(f.id()).isZero();
            assertThat(f.type()).isEqualTo(Frame.BUSY);
            assertThat(Frame.read(s.getInputStream())).isNull();
        }
        assertThat(server.accepted.get()).isEqualTo(1);
        server.stop(Duration.ofSeconds(1));
    }

    @Test
    void aPoolOfOneServesTheSecondClientOnlyAfterTheFirstLeaves() throws Exception {
        try (ExecutorService one = Executors.newFixedThreadPool(1)) {
            SyncServer server = new SyncServer(one, users, 5_000);
            Socket first = login(server);
            try (Socket second = connect(server)) {
                second.setSoTimeout(300);
                assertThatThrownBy(() -> Frame.read(second.getInputStream()))
                        .isInstanceOf(java.net.SocketTimeoutException.class);
                first.close();
                second.setSoTimeout(5_000);
                assertThat(Frame.read(second.getInputStream()).type())
                        .isEqualTo(Frame.CHALLENGE);
            }
            server.stop(Duration.ofSeconds(1));
        }
    }

    @Test
    void stopFinishesTheRequestInProgressAndCutsNothing() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        try (Socket busy = login(server); Socket idle = login(server)) {
            send(busy, new Frame(1, Frame.WAIT, Service.millis(400)));
            Thread.sleep(100);                  // the server is inside WAIT now
            int cut = server.stop(Duration.ofSeconds(3));
            assertThat(cut).isZero();
            Frame answer = Frame.read(busy.getInputStream());
            assertThat(answer.id()).isEqualTo(1);
            assertThat(answer.type()).isEqualTo(Frame.OK);
            assertThat(Frame.read(busy.getInputStream())).isNull();
            assertThat(Frame.read(idle.getInputStream())).isNull();   // idle: closed at once
        }
    }

    @Test
    void stopCutsWhatDoesNotFinishWithinTheLimit() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        try (Socket slow = login(server)) {
            send(slow, new Frame(1, Frame.WAIT, Service.millis(3_000)));
            Thread.sleep(100);
            long start = System.nanoTime();
            assertThat(server.stop(Duration.ofMillis(200))).isEqualTo(1);
            assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(1_500);
        }
    }

    @Test
    void afterStopNoNewConnectionsAreAccepted() throws Exception {
        SyncServer server = new SyncServer(threads, users, 5_000);
        var address = server.address();
        server.stop(Duration.ofSeconds(1));
        assertThatThrownBy(() -> new Socket(address.getAddress(), address.getPort()))
                .isInstanceOf(IOException.class);
    }
}
