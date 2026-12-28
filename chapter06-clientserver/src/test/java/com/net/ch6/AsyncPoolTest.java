package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.io.EOFException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AsyncPoolTest {

    private final Ed25519PrivateKeyParameters key = Login.newKey();
    private final ExecutorService workers = Executors.newFixedThreadPool(4);
    private final List<AsyncPool> pools = new ArrayList<>();
    private AsyncServer server;
    private EventLoop client;

    @BeforeEach
    void start() throws IOException {
        server = new AsyncServer(1, workers, Map.of(Login.id(key), "alice"), 10_000);
        client = new EventLoop("client-loop", _ -> { });
    }

    @AfterEach
    void stop() throws Exception {
        pools.forEach(AsyncPool::close);
        server.stop(Duration.ofMillis(300));
        client.stop();
        workers.shutdownNow();
    }

    private AsyncPool pool(AsyncServer s, int max, long borrowMillis, long idleMillis,
            long lifetimeMillis, int maxWaiting) throws IOException {
        return pool(s.address(), max, borrowMillis, idleMillis, lifetimeMillis, maxWaiting);
    }

    private AsyncPool pool(InetSocketAddress address, int max, long borrowMillis,
            long idleMillis, long lifetimeMillis, int maxWaiting) {
        AsyncPool pool = new AsyncPool(client, address, key, new SyncPool.Settings(max,
                Duration.ofMillis(borrowMillis), Duration.ofMillis(idleMillis),
                Duration.ofMillis(lifetimeMillis), Duration.ofSeconds(1),
                Duration.ofSeconds(10)), maxWaiting);
        pools.add(pool);
        return pool;
    }

    private AsyncPool pool(int max, int maxWaiting) throws IOException {
        return pool(server, max, 2_000, 30_000, 60_000, maxWaiting);
    }

    private static <T> T get(CompletableFuture<T> f) throws Exception {
        return f.get(5, TimeUnit.SECONDS);
    }

    private static Throwable failure(CompletableFuture<?> f) {
        return catchThrowableOfType(ExecutionException.class,
                () -> f.get(5, TimeUnit.SECONDS)).getCause();
    }

    private static CompletableFuture<Frame> ping(AsyncConnection c) {
        return c.call(Frame.PING, new byte[0]);
    }

    @Test
    void withLendsAConnectionAndGivesItBackWhenTheAnswerIsThere() throws Exception {
        AsyncPool pool = pool(2, 10);
        for (int i = 0; i < 100; i++) {
            assertThat(get(pool.with(AsyncPoolTest::ping)).type()).isEqualTo(Frame.OK);
        }
        assertThat(pool.opened.get()).isEqualTo(1);
    }

    @Test
    void manyCallsAtOnceShareFewConnections() throws Exception {
        AsyncPool pool = pool(3, 1_000);
        List<CompletableFuture<Frame>> calls = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            calls.add(pool.with(c -> c.call(Frame.WAIT, Service.millis(20))));
        }
        for (var f : calls) {
            assertThat(get(f).type()).isEqualTo(Frame.OK);
        }
        assertThat(pool.opened.get()).isLessThanOrEqualTo(3);
    }

    @Test
    void aBorrowerWaitsInAQueueAndGetsTheConnectionThatIsGivenBack() throws Exception {
        AsyncPool pool = pool(1, 10);
        AsyncConnection first = get(pool.acquire());
        CompletableFuture<AsyncConnection> second = pool.acquire();
        Thread.sleep(100);
        assertThat(second.isDone()).isFalse();
        pool.release(first);
        assertThat(get(second)).isSameAs(first);
        assertThat(pool.opened.get()).isEqualTo(1);
    }

    @Test
    void aBorrowerThatWaitsTooLongGetsATimeout() throws Exception {
        AsyncPool pool = pool(server, 1, 200, 30_000, 60_000, 10);
        get(pool.acquire());                              // never given back
        long start = System.nanoTime();
        assertThat(failure(pool.acquire())).isInstanceOf(TimeoutException.class)
                .hasMessage("no connection became free");
        assertThat((System.nanoTime() - start) / 1_000_000).isBetween(190L, 1_500L);
    }

    @Test
    void theQueueOfWaitersHasALimitToo() throws Exception {
        AsyncPool pool = pool(1, 2);
        AsyncConnection held = get(pool.acquire());
        CompletableFuture<AsyncConnection> a = pool.acquire();
        CompletableFuture<AsyncConnection> b = pool.acquire();
        long start = System.nanoTime();
        assertThat(failure(pool.acquire())).isInstanceOf(RejectedExecutionException.class)
                .hasMessage("too many are waiting");
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(500);   // at once
        pool.release(held);
        assertThat(get(a)).isSameAs(held);
        pool.release(get(a));
        assertThat(get(b)).isSameAs(held);
    }

    @Test
    void aBorrowerWhoHasGoneDoesNotTakeTheConnectionWithIt() throws Exception {
        AsyncPool pool = pool(server, 1, 5_000, 30_000, 60_000, 10);
        AsyncConnection held = get(pool.acquire());
        CompletableFuture<AsyncConnection> gone = pool.acquire();
        Thread.sleep(50);
        gone.cancel(true);                                // complete() will return false
        pool.release(held);
        long start = System.nanoTime();
        AsyncConnection again = get(pool.acquire());       // would wait for ever if it were lost
        assertThat(again).isSameAs(held);
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(1_000);
        assertThat(pool.opened.get()).isEqualTo(1);
    }

    @Test
    void aFailedOpeningDoesNotLoseThePlace() throws Exception {
        int port;
        try (ServerSocket free = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = free.getLocalPort();
        }
        AsyncPool pool = pool(new InetSocketAddress(InetAddress.getLoopbackAddress(), port),
                1, 5_000, 30_000, 60_000, 10);
        for (int i = 0; i < 4; i++) {                     // with a lost place: a timeout
            assertThat(failure(pool.acquire())).isInstanceOf(IOException.class);
        }
        assertThat(pool.opened.get()).isZero();
    }

    @Test
    void aConnectionThatIsNoLongerUsableIsNotLentAgain() throws Exception {
        AsyncPool pool = pool(1, 10);
        AsyncConnection c = get(pool.acquire());
        c.close();
        Thread.sleep(50);
        pool.release(c);
        AsyncConnection next = get(pool.acquire());
        assertThat(next).isNotSameAs(c);
        assertThat(pool.opened.get()).isEqualTo(2);
        assertThat(get(ping(next)).type()).isEqualTo(Frame.OK);
    }

    @Test
    void withGivesTheConnectionBackAlsoWhenTheWorkFails() throws Exception {
        AsyncPool pool = pool(1, 10);
        CompletableFuture<Frame> failing = pool.with(
                _ -> CompletableFuture.failedFuture(new IOException("no good")));
        assertThat(failure(failing)).isInstanceOf(IOException.class).hasMessage("no good");
        CompletableFuture<Frame> throwing = pool.with(_ -> {
            throw new IllegalStateException("thrown");
        });
        assertThat(failure(throwing)).isInstanceOf(IllegalStateException.class);
        assertThat(get(pool.with(AsyncPoolTest::ping)).type()).isEqualTo(Frame.OK);
        assertThat(pool.opened.get()).isEqualTo(1);        // the place was never lost
    }

    @Test
    void oldConnectionsAreReplacedAfterTheirLifetime() throws Exception {
        AsyncPool pool = pool(server, 1, 2_000, 30_000, 200, 10);
        for (int i = 0; i < 6; i++) {
            get(pool.with(c -> c.call(Frame.WAIT, Service.millis(80))));
        }
        assertThat(pool.opened.get()).isBetween(2, 4);
    }

    @Test
    void connectionsThatRestTooLongAreClosed() throws Exception {
        AsyncPool pool = pool(server, 1, 2_000, 200, 60_000, 10);
        get(pool.with(AsyncPoolTest::ping));
        Thread.sleep(600);
        get(pool.with(AsyncPoolTest::ping));
        assertThat(pool.opened.get()).isEqualTo(2);
    }

    @Test
    void aConnectionTheServerClosedIsNoticedAtOnceAndNoCallFails() throws Exception {
        AsyncServer shortLived = new AsyncServer(1, workers, Map.of(Login.id(key), "alice"), 200);
        try {
            AsyncPool pool = pool(shortLived, 1, 2_000, 30_000, 60_000, 10);
            get(pool.with(AsyncPoolTest::ping));
            Thread.sleep(600);                            // the server closes the idle client
            assertThat(get(pool.with(AsyncPoolTest::ping)).type()).isEqualTo(Frame.OK);
            assertThat(pool.opened.get()).isEqualTo(2);
        } finally {
            pools.forEach(AsyncPool::close);
            shortLived.stop(Duration.ofMillis(300));
        }
    }

    @Test
    void aClosedPoolFailsWaitersAndNewBorrowersAndClosesWhatComesBack() throws Exception {
        AsyncPool pool = pool(1, 10);
        AsyncConnection held = get(pool.acquire());
        CompletableFuture<AsyncConnection> waiting = pool.acquire();
        Thread.sleep(50);
        pool.close();
        assertThat(failure(waiting)).isInstanceOf(IOException.class)
                .hasMessage("the pool is closed");
        assertThat(failure(pool.acquire())).isInstanceOf(IOException.class)
                .hasMessage("the pool is closed");
        pool.release(held);                               // closed, not kept
        Thread.sleep(100);
        assertThat(failure(held.call(Frame.PING, new byte[0]))).isInstanceOf(EOFException.class);
    }
}
