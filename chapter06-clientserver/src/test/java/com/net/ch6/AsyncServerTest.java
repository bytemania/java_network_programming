package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AsyncServerTest {

    private final Ed25519PrivateKeyParameters key = Login.newKey();
    private final Map<String, String> users = Map.of(Login.id(key), "alice");
    private final List<ExecutorService> pools = new ArrayList<>();
    private final List<AsyncServer> servers = new ArrayList<>();
    private final List<Socket> sockets = new ArrayList<>();

    @AfterEach
    void stop() throws Exception {
        for (Socket s : sockets) {
            s.close();
        }
        for (AsyncServer s : servers) {
            s.stop(Duration.ofMillis(200));
        }
        pools.forEach(ExecutorService::shutdownNow);
    }

    private AsyncServer server(int loops, ExecutorService workers, int idleMillis)
            throws IOException {
        pools.add(workers);
        AsyncServer s = new AsyncServer(loops, workers, users, idleMillis);
        servers.add(s);
        return s;
    }

    private AsyncServer server(int loops, int idleMillis) throws IOException {
        return server(loops, Executors.newFixedThreadPool(4), idleMillis);
    }

    private Socket raw(AsyncServer s) throws IOException {
        Socket socket = new Socket(s.address().getAddress(), s.address().getPort());
        socket.setSoTimeout(5_000);
        sockets.add(socket);
        return socket;
    }

    /** A raw client that has logged in. */
    private Socket rawLogin(AsyncServer s) throws IOException {
        Socket socket = raw(s);
        Frame challenge = Frame.read(socket.getInputStream());
        send(socket, new Frame(0, Frame.LOGIN, Login.answer(key, challenge.payload())));
        assertThat(Frame.read(socket.getInputStream()).type()).isEqualTo(Frame.OK);
        return socket;
    }

    private static void send(Socket s, Frame f) throws IOException {
        s.getOutputStream().write(f.encode().array());
    }

    private static boolean closedWithin(Socket s) throws IOException {
        try {
            return s.getInputStream().read() == -1;
        } catch (SocketException e) {
            return true;
        }
    }

    @Test
    void aSyncConnectionLogsInAndGetsAnswers() throws Exception {
        AsyncServer server = server(2, 5_000);
        try (SyncConnection c = new SyncConnection(server.address(), key, 5_000)) {
            assertThat(new String(c.call(Frame.WHOAMI, new byte[0]).payload()))
                    .isEqualTo("alice");
            assertThat(c.call(Frame.ECHO, new byte[] {1, 2}).payload()).containsExactly(1, 2);
            assertThat(c.call(Frame.WAIT, Service.millis(30)).type()).isEqualTo(Frame.OK);
            assertThat(c.call((byte) 99, new byte[0]).type()).isEqualTo(Frame.FAILED);
            assertThat(c.call(Frame.PING, new byte[0]).type()).isEqualTo(Frame.OK);
        }
    }

    @Test
    void theServerSpeaksFirstWithAChallenge() throws Exception {
        AsyncServer server = server(1, 5_000);
        Frame f = Frame.read(raw(server).getInputStream());
        assertThat(f.id()).isZero();
        assertThat(f.type()).isEqualTo(Frame.CHALLENGE);
        assertThat(f.payload()).hasSize(32);
    }

    @Test
    void anUnknownKeyIsFailedAndClosedAfterTheAnswer() throws Exception {
        AsyncServer server = server(1, 5_000);
        assertThatThrownBy(() -> new SyncConnection(server.address(), Login.newKey(), 2_000))
                .isInstanceOf(IOException.class).hasMessage("login refused");
        Socket s = raw(server);
        Frame challenge = Frame.read(s.getInputStream());
        send(s, new Frame(0, Frame.LOGIN, Login.answer(Login.newKey(), challenge.payload())));
        assertThat(Frame.read(s.getInputStream()).type()).isEqualTo(Frame.FAILED);
        assertThat(closedWithin(s)).isTrue();
    }

    @Test
    void aFirstFrameThatIsNotALoginIsFailed() throws Exception {
        AsyncServer server = server(1, 5_000);
        Socket s = raw(server);
        Frame.read(s.getInputStream());
        send(s, new Frame(0, Frame.PING, new byte[0]));
        assertThat(Frame.read(s.getInputStream()).type()).isEqualTo(Frame.FAILED);
        assertThat(closedWithin(s)).isTrue();
    }

    @Test
    void answersComeInTheOrderInWhichTheyAreReadyNotTheOrderOfTheRequests() throws Exception {
        AsyncServer server = server(1, 5_000);
        Socket s = rawLogin(server);
        send(s, new Frame(1, Frame.WAIT, Service.millis(300)));
        send(s, new Frame(2, Frame.PING, new byte[0]));
        Frame first = Frame.read(s.getInputStream());
        Frame second = Frame.read(s.getInputStream());
        assertThat(first.id()).isEqualTo(2);              // overtakes request 1
        assertThat(second.id()).isEqualTo(1);
        assertThat(second.type()).isEqualTo(Frame.OK);
    }

    @Test
    void whenNoWorkerIsFreeTheRequestIsAnsweredBusyAtOnce() throws Exception {
        ExecutorService one = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
                new SynchronousQueue<>());
        AsyncServer server = server(1, one, 5_000);
        Socket s = rawLogin(server);
        send(s, new Frame(1, Frame.WAIT, Service.millis(300)));
        Thread.sleep(50);                                 // the worker is inside request 1
        send(s, new Frame(2, Frame.PING, new byte[0]));
        long start = System.nanoTime();
        Frame busy = Frame.read(s.getInputStream());
        assertThat(busy.id()).isEqualTo(2);
        assertThat(busy.type()).isEqualTo(Frame.BUSY);
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(200);
        assertThat(Frame.read(s.getInputStream()).type()).isEqualTo(Frame.OK);   // request 1
        assertThat(server.refused.get()).isEqualTo(1);
    }

    @Test
    void aClientThatSaysNothingIsClosedAfterTheIdleLimit() throws Exception {
        AsyncServer server = server(1, 300);
        Socket silent = raw(server);                      // never logs in
        assertThat(Frame.read(silent.getInputStream()).type()).isEqualTo(Frame.CHALLENGE);
        Socket loggedIn = rawLogin(server);
        long start = System.nanoTime();
        assertThat(closedWithin(silent)).isTrue();
        assertThat(closedWithin(loggedIn)).isTrue();
        assertThat((System.nanoTime() - start) / 1_000_000).isBetween(250L, 3_000L);
    }

    @Test
    void theIdleLimitDoesNotCutARequestThatIsStillBeingWorkedOn() throws Exception {
        AsyncServer server = server(1, 200);
        Socket s = rawLogin(server);
        send(s, new Frame(1, Frame.WAIT, Service.millis(700)));
        Frame answer = Frame.read(s.getInputStream());
        assertThat(answer.id()).isEqualTo(1);
        assertThat(answer.type()).isEqualTo(Frame.OK);
    }

    @Test
    void halfAFrameIsCutLongBeforeTheIdleLimit() throws Exception {
        AsyncServer server = server(1, 30_000);
        Socket half = rawLogin(server);
        Socket whole = rawLogin(server);
        long start = System.nanoTime();
        half.getOutputStream().write(0);                  // one byte, and no more

        assertThat(closedWithin(half)).isTrue();

        assertThat((System.nanoTime() - start) / 1_000_000).isBetween(900L, 3_500L);
        assertThat(server.loops[0].buffers.lent()).isZero();
        send(whole, new Frame(1, Frame.PING, new byte[0]));       // idle is not half
        assertThat(Frame.read(whole.getInputStream()).type()).isEqualTo(Frame.OK);
    }

    @Test
    void aClientWithoutAPlaceGetsBusyInsteadOfTheChallenge() throws Exception {
        AsyncServer server = server(1, 30_000);
        for (int i = 0; i < AsyncServer.MAX_CLIENTS; i++) {
            Frame.read(raw(server).getInputStream());     // one after the other
        }

        Socket extra = raw(server);
        Frame busy = Frame.read(extra.getInputStream());

        assertThat(busy.id()).isZero();
        assertThat(busy.type()).isEqualTo(Frame.BUSY);
        assertThat(closedWithin(extra)).isTrue();

        sockets.getFirst().close();                       // a place becomes free
        long end = System.nanoTime() + 5_000_000_000L;
        while (server.clients.get() == AsyncServer.MAX_CLIENTS && System.nanoTime() < end) {
            Thread.sleep(10);
        }
        assertThat(Frame.read(raw(server).getInputStream()).type())
                .isEqualTo(Frame.CHALLENGE);
    }

    @Test
    void manyIdleConnectionsNeedOnlyOneBuffer() throws Exception {
        AsyncServer server = server(1, 30_000);
        List<SyncConnection> clients = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            clients.add(new SyncConnection(server.address(), key, 5_000));
        }
        assertThat(server.loops[0].buffers.lent()).isZero();       // idle: no buffers
        assertThat(server.loops[0].buffers.total()).isEqualTo(1);  // one served them all
        for (SyncConnection c : clients) {
            c.close();
        }
    }

    @Test
    void connectionsAreDealtOutToAllLoops() throws Exception {
        AsyncServer server = server(2, 5_000);
        try (SyncConnection a = new SyncConnection(server.address(), key, 5_000);
                SyncConnection b = new SyncConnection(server.address(), key, 5_000)) {
            assertThat(a.usable()).isTrue();
            assertThat(b.usable()).isTrue();
            assertThat(server.accepted.get()).isEqualTo(2);
            assertThat(server.loops[0].buffers.total()).isEqualTo(1);
            assertThat(server.loops[1].buffers.total()).isEqualTo(1);
        }
    }

    @Test
    void stopFinishesTheRequestInProgressAndClosesIdleClients() throws Exception {
        AsyncServer server = server(2, 5_000);
        Socket busy = rawLogin(server);
        Socket idle = rawLogin(server);
        send(busy, new Frame(1, Frame.WAIT, Service.millis(400)));
        Thread.sleep(100);
        assertThat(server.stop(Duration.ofSeconds(3))).isZero();
        Frame answer = Frame.read(busy.getInputStream());
        assertThat(answer.id()).isEqualTo(1);
        assertThat(answer.type()).isEqualTo(Frame.OK);
        assertThat(closedWithin(busy)).isTrue();
        assertThat(closedWithin(idle)).isTrue();
        assertThatThrownBy(() -> raw(server)).isInstanceOf(IOException.class);
    }

    @Test
    void stopCutsWhatDoesNotFinishWithinTheLimit() throws Exception {
        AsyncServer server = server(1, 10_000);
        Socket slow = rawLogin(server);
        send(slow, new Frame(1, Frame.WAIT, Service.millis(3_000)));
        Thread.sleep(100);
        long start = System.nanoTime();
        assertThat(server.stop(Duration.ofMillis(200))).isEqualTo(1);
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(1_500);
        assertThat(closedWithin(slow)).isTrue();
    }

    @Test
    void afterStopTheLoopsEnd() throws Exception {
        AsyncServer server = server(2, 5_000);
        server.stop(Duration.ofSeconds(1));
        long end = System.nanoTime() + 2_000_000_000L;
        while ((server.loops[0].selector.isOpen() || server.loops[1].selector.isOpen())
                && System.nanoTime() < end) {
            Thread.sleep(10);
        }
        assertThat(server.loops[0].selector.isOpen()).isFalse();
        assertThat(server.loops[1].selector.isOpen()).isFalse();
    }
}
