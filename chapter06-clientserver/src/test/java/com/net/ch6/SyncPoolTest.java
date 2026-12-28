package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeoutException;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SyncPoolTest {

    private final Ed25519PrivateKeyParameters alice = Login.newKey();
    private final Ed25519PrivateKeyParameters bob = Login.newKey();
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
    private final List<SyncPool> pools = new ArrayList<>();
    private SyncServer server;

    @BeforeEach
    void start() throws IOException {
        server = serverWithIdleLimit(5_000);
    }

    @AfterEach
    void stop() throws Exception {
        pools.forEach(SyncPool::close);
        server.stop(Duration.ofSeconds(1));
        threads.shutdownNow();
    }

    private SyncServer serverWithIdleLimit(int millis) throws IOException {
        return new SyncServer(threads,
                Map.of(Login.id(alice), "alice", Login.id(bob), "bob"), millis);
    }

    /** The same arguments as the pool() helper of SyncPoolDemo. */
    private SyncPool pool(SyncServer s, Ed25519PrivateKeyParameters key, int max, long idle,
            long lifetime, long ping) {
        return pool(s, key, max, idle, lifetime, ping, 1_000, _ -> { });
    }

    private SyncPool pool(SyncServer s, Ed25519PrivateKeyParameters key, int max, long idle,
            long lifetime, long ping, long leak, java.util.function.Consumer<String> log) {
        SyncPool pool = new SyncPool(s.address(), key, new SyncPool.Settings(max,
                Duration.ofMillis(200), Duration.ofMillis(idle), Duration.ofMillis(lifetime),
                Duration.ofMillis(ping), Duration.ofMillis(leak)), log);
        pools.add(pool);
        return pool;
    }

    @Test
    void oneConnectionServesManyCalls() throws Exception {
        SyncPool pool = pool(server, alice, 2, 5_000, 60_000, 5_000);
        for (int i = 0; i < 100; i++) {
            try (SyncPool.Lease c = pool.borrow()) {
                assertThat(c.call(Frame.ECHO, new byte[10]).type()).isEqualTo(Frame.OK);
            }
        }
        assertThat(pool.opened.get()).isEqualTo(1);
        assertThat(pool.idle()).isEqualTo(1);
    }

    @Test
    void aBorrowerWaitsOnlyForTheLimitAndThenGetsAnException() throws Exception {
        SyncPool pool = pool(server, alice, 2, 5_000, 60_000, 5_000);
        try (SyncPool.Lease _ = pool.borrow(); SyncPool.Lease _ = pool.borrow()) {
            long start = System.nanoTime();
            assertThatThrownBy(pool::borrow).isInstanceOf(TimeoutException.class)
                    .hasMessage("no connection became free");
            assertThat((System.nanoTime() - start) / 1_000_000).isBetween(190L, 1_000L);
        }
    }

    @Test
    void aWaitingBorrowerGetsTheConnectionThatIsGivenBack() throws Exception {
        SyncPool pool = pool(server, alice, 1, 5_000, 60_000, 5_000);
        SyncPool.Lease first = pool.borrow();
        Future<Integer> second = threads.submit(() -> {
            try (SyncPool.Lease c = pool.borrow()) {
                return c.call(Frame.PING, new byte[0]).id();
            }
        });
        Thread.sleep(50);
        first.call(Frame.PING, new byte[0]);
        first.close();
        assertThat(second.get()).isEqualTo(2);       // the same connection: its second call
        assertThat(pool.opened.get()).isEqualTo(1);
    }

    @Test
    void aLeaseGivenBackTwiceCountsOnceAndIsDead() throws Exception {
        SyncPool pool = pool(server, alice, 2, 5_000, 60_000, 5_000);
        SyncPool.Lease a = pool.borrow();
        a.close();
        a.close();
        assertThat(pool.idle()).isEqualTo(1);
        assertThatThrownBy(() -> a.call(Frame.PING, new byte[0]))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("the connection was given back");
        // both places are still there: two borrowers at once are possible
        try (SyncPool.Lease _ = pool.borrow(); SyncPool.Lease _ = pool.borrow()) {
            assertThat(pool.opened.get()).isEqualTo(2);
        }
    }

    @Test
    void aFailedOpeningDoesNotLoseThePlace() throws Exception {
        SyncServer gone = serverWithIdleLimit(5_000);
        gone.stop(Duration.ofSeconds(1));
        SyncPool pool = pool(gone, alice, 1, 5_000, 60_000, 5_000);
        for (int i = 0; i < 4; i++) {            // with a lost place the second would time out
            assertThatThrownBy(pool::borrow).isInstanceOf(IOException.class);
        }
        assertThat(pool.opened.get()).isZero();
    }

    @Test
    void aConnectionThatFailedIsNotGivenBackToThePool() throws Exception {
        SyncServer shortLived = serverWithIdleLimit(100);
        SyncPool pool = pool(shortLived, alice, 1, 5_000, 60_000, 5_000);
        try (SyncPool.Lease c = pool.borrow()) {
            Thread.sleep(300);                   // the server closes the connection
            assertThatThrownBy(() -> c.call(Frame.PING, new byte[0]))
                    .isInstanceOf(IOException.class);
        }
        assertThat(pool.idle()).isZero();
        assertThat(pool.discarded.get()).isEqualTo(1);
        shortLived.stop(Duration.ofSeconds(1));
    }

    @Test
    void withoutATestAConnectionThatTheServerClosedIsLentAndFails() throws Exception {
        SyncServer shortLived = serverWithIdleLimit(300);
        SyncPool pool = pool(shortLived, alice, 1, 5_000, 60_000, 5_000);
        try (SyncPool.Lease c = pool.borrow()) {
            c.call(Frame.PING, new byte[0]);
        }
        Thread.sleep(600);
        try (SyncPool.Lease c = pool.borrow()) {
            assertThatThrownBy(() -> c.call(Frame.PING, new byte[0]))
                    .isInstanceOf(IOException.class);
        }
        assertThat(pool.opened.get()).isEqualTo(1);
        shortLived.stop(Duration.ofSeconds(1));
    }

    @Test
    void aPingAfterARestFindsTheDeadConnectionAndOpensAnother() throws Exception {
        SyncServer shortLived = serverWithIdleLimit(300);
        SyncPool pool = pool(shortLived, alice, 1, 5_000, 60_000, 100);
        for (int i = 0; i < 2; i++) {
            try (SyncPool.Lease c = pool.borrow()) {
                assertThat(c.call(Frame.PING, new byte[0]).type()).isEqualTo(Frame.OK);
            }
            Thread.sleep(600);
        }
        assertThat(pool.opened.get()).isEqualTo(2);
        shortLived.stop(Duration.ofSeconds(1));
    }

    @Test
    void aShortIdleLimitGivesUpTheConnectionBeforeTheServerDoes() throws Exception {
        SyncServer shortLived = serverWithIdleLimit(600);
        SyncPool pool = pool(shortLived, alice, 1, 200, 60_000, 5_000);
        for (int i = 0; i < 2; i++) {
            try (SyncPool.Lease c = pool.borrow()) {
                assertThat(c.call(Frame.PING, new byte[0]).type()).isEqualTo(Frame.OK);
            }
            Thread.sleep(450);
        }
        assertThat(pool.opened.get()).isEqualTo(2);
        assertThat(pool.discarded.get()).isGreaterThanOrEqualTo(1);
        shortLived.stop(Duration.ofSeconds(1));
    }

    @Test
    void theMaintenanceThreadClosesIdleConnectionsOnItsOwn() throws Exception {
        SyncPool pool = pool(server, alice, 1, 150, 60_000, 5_000);
        try (SyncPool.Lease c = pool.borrow()) {
            c.call(Frame.PING, new byte[0]);
        }
        assertThat(pool.idle()).isEqualTo(1);
        Thread.sleep(500);
        assertThat(pool.idle()).isZero();
        assertThat(pool.discarded.get()).isEqualTo(1);
    }

    @Test
    void oldConnectionsAreReplacedAfterTheirLifetime() throws Exception {
        SyncPool pool = pool(server, alice, 1, 5_000, 200, 5_000);
        for (int i = 0; i < 10; i++) {
            try (SyncPool.Lease c = pool.borrow()) {
                c.call(Frame.WAIT, Service.millis(50));
            }
        }
        assertThat(pool.opened.get()).isBetween(2, 5);       // 3 in the book
    }

    @Test
    void theLifetimeIsUpToTenPercentShorter() {
        SyncPool.Settings s = SyncPool.Settings.of(4);
        assertThat(s.max()).isEqualTo(4);
        for (int i = 0; i < 1_000; i++) {
            assertThat(s.randomLifetime()).isBetween(
                    (long) (s.lifetime().toNanos() * 0.9), s.lifetime().toNanos());
        }
    }

    @Test
    void aLeaseThatIsNotGivenBackIsReportedOnceWithTheNameOfTheThread() throws Exception {
        List<String> reports = Collections.synchronizedList(new ArrayList<>());
        SyncPool pool = pool(server, alice, 1, 5_000, 60_000, 5_000, 200, reports::add);
        Thread.currentThread().setName("worker-7");
        try (SyncPool.Lease _ = pool.borrow()) {
            Thread.sleep(700);
        } finally {
            Thread.currentThread().setName("test");
        }
        assertThat(reports).containsExactly("  possible leak: borrowed by worker-7");
    }

    @Test
    void aClosedPoolRefusesBorrowersAndDiscardsWhatIsGivenBackLater() throws Exception {
        SyncPool pool = pool(server, alice, 2, 5_000, 60_000, 5_000);
        SyncPool.Lease lent = pool.borrow();
        try (SyncPool.Lease c = pool.borrow()) {
            c.call(Frame.PING, new byte[0]);
        }
        pool.close();
        assertThat(pool.idle()).isZero();
        assertThatThrownBy(pool::borrow).isInstanceOf(IOException.class)
                .hasMessage("the pool is closed");
        lent.close();
        assertThat(pool.idle()).isZero();
        assertThat(pool.discarded.get()).isEqualTo(2);
    }

    @Test
    void onePoolPerUserKeepsTheIdentities() throws Exception {
        SyncPool alices = pool(server, alice, 1, 5_000, 60_000, 5_000);
        SyncPool bobs = pool(server, bob, 1, 5_000, 60_000, 5_000);
        try (SyncPool.Lease c = alices.borrow(); SyncPool.Lease d = bobs.borrow()) {
            assertThat(new String(c.call(Frame.WHOAMI, new byte[0]).payload())).isEqualTo("alice");
            assertThat(new String(d.call(Frame.WHOAMI, new byte[0]).payload())).isEqualTo("bob");
        }
    }

    @Test
    void manyThreadsShareFewConnections() throws Exception {
        SyncPool pool = new SyncPool(server.address(), alice, new SyncPool.Settings(3,
                Duration.ofSeconds(5), Duration.ofSeconds(30), Duration.ofMinutes(1),
                Duration.ofSeconds(1), Duration.ofSeconds(10)), _ -> { });
        pools.add(pool);
        List<Future<Integer>> results = new ArrayList<>();
        for (int t = 0; t < 20; t++) {
            results.add(threads.submit(() -> {
                int ok = 0;
                for (int i = 0; i < 10; i++) {
                    try (SyncPool.Lease c = pool.borrow()) {
                        ok += c.call(Frame.WAIT, Service.millis(2)).type() == Frame.OK ? 1 : 0;
                    }
                }
                return ok;
            }));
        }
        int total = 0;
        for (Future<Integer> f : results) {
            total += f.get();
        }
        assertThat(total).isEqualTo(200);
        assertThat(pool.opened.get()).isLessThanOrEqualTo(3);
    }
}
