package com.net.ch6;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** What a connection pool has to get right, one case after the other. */
public class SyncPoolDemo {

    static final Ed25519PrivateKeyParameters ALICE = Login.newKey();
    static final Ed25519PrivateKeyParameters BOB = Login.newKey();

    /** One way of dealing with a server that closes idle connections. */
    record Stale(String name, String result, int opened) {
        @Override
        public String toString() {
            return "%-24s %s%d opened".formatted(name, result, opened);
        }
    }

    record Findings(int opened100, String thirdBorrower, long thirdMillis, int idleAfterTwice,
            String usedAfterwards, List<Stale> stale, int lifetimeOpened,
            String timeoutMessage, boolean timeoutUsable, String alice, String bob) { }

    public static void main() throws Exception {
        run(IO::println);
        System.exit(0);
    }

    static Findings run(Consumer<String> log) throws Exception {
        Map<String, String> users = Map.of(Login.id(ALICE), "alice",
                Login.id(BOB), "bob");
        SyncServer server = new SyncServer(
                Executors.newVirtualThreadPerTaskExecutor(), users, 600);
        List<SyncPool> pools = new ArrayList<>();

        SyncPool pool = pool(server, ALICE, 2, 5_000, 60_000, 5_000, log);
        pools.add(pool);
        for (int i = 0; i < 100; i++) {
            try (SyncPool.Lease c = pool.borrow()) {
                c.call(Frame.ECHO, new byte[10]);
            }
        }
        int opened100 = pool.opened.get();
        log.accept("100 calls: " + opened100 + " connection opened");

        SyncPool.Lease a = pool.borrow(), b = pool.borrow();
        long start = System.nanoTime();
        String third = null;
        long thirdMillis = 0;
        try {
            pool.borrow();
        } catch (TimeoutException e) {
            third = e.getMessage();
            thirdMillis = (System.nanoTime() - start) / 1_000_000;
            log.accept("third borrower: %s after %d ms".formatted(third, thirdMillis));
        }
        a.close();
        a.close();
        int idleAfterTwice = pool.idle();
        log.accept("a given back twice: " + idleAfterTwice + " idle");
        String usedAfterwards = null;
        try {
            a.call(Frame.PING, new byte[0]);
        } catch (IllegalStateException e) {
            usedAfterwards = e.getMessage();
            log.accept("a used afterwards: " + usedAfterwards);
        }
        Thread.sleep(1_100);                     // b is still lent: the leak is reported
        b.close();
        pool.close();

        log.accept("the server closes connections that are idle for 600 ms:");
        List<Stale> stale = new ArrayList<>();
        stale.add(stale("  no test", pool(server, ALICE, 1, 5_000, 60_000, 5_000, log), log));
        stale.add(stale("  ping after 300 ms idle",
                pool(server, ALICE, 1, 5_000, 60_000, 300, log), log));
        stale.add(stale("  at most 400 ms idle",
                pool(server, ALICE, 1, 400, 60_000, 5_000, log), log));

        pool = pool(server, ALICE, 1, 5_000, 200, 5_000, log);
        pools.add(pool);
        for (int i = 0; i < 10; i++) {
            try (SyncPool.Lease c = pool.borrow()) {
                c.call(Frame.WAIT, Service.millis(50));
            }
        }
        int lifetimeOpened = pool.opened.get();
        log.accept("lifetime 200 ms, 10 calls of 50 ms: " + lifetimeOpened
                + " connections opened");

        String timeoutMessage = null;
        boolean timeoutUsable = true;
        try (SyncConnection c = new SyncConnection(server.address(), ALICE, 100)) {
            try {
                c.call(Frame.WAIT, Service.millis(200));
            } catch (IOException e) {
                timeoutMessage = e.getMessage();
                timeoutUsable = c.usable();
                log.accept("call with a timeout: " + timeoutMessage
                        + "; usable: " + timeoutUsable);
            }
        }

        SyncPool alices = pool(server, ALICE, 1, 5_000, 60_000, 5_000, log);
        SyncPool bobs = pool(server, BOB, 1, 5_000, 60_000, 5_000, log);
        pools.add(alices);
        pools.add(bobs);
        String alice;
        String bob;
        try (SyncPool.Lease c = alices.borrow(); SyncPool.Lease d = bobs.borrow()) {
            alice = new String(c.call(Frame.WHOAMI, new byte[0]).payload());
            bob = new String(d.call(Frame.WHOAMI, new byte[0]).payload());
            log.accept("one pool per user: " + alice + ", " + bob);
        }
        pools.forEach(SyncPool::close);
        server.stop(Duration.ofSeconds(1));
        return new Findings(opened100, third, thirdMillis, idleAfterTwice, usedAfterwards,
                stale, lifetimeOpened, timeoutMessage, timeoutUsable, alice, bob);
    }

    static SyncPool pool(SyncServer server, Ed25519PrivateKeyParameters key, int max,
            long idle, long lifetime, long ping, Consumer<String> log) {
        return new SyncPool(server.address(), key, new SyncPool.Settings(max,
                Duration.ofMillis(200), Duration.ofMillis(idle),
                Duration.ofMillis(lifetime), Duration.ofMillis(ping),
                Duration.ofSeconds(1)), log);
    }

    /** Two calls with 800 ms between them; what the second one meets, and the connections used. */
    static Stale stale(String name, SyncPool pool, Consumer<String> log) throws Exception {
        String result = "both calls answered, ";
        for (int i = 0; i < 2; i++) {
            try (SyncPool.Lease c = pool.borrow()) {
                c.call(Frame.PING, new byte[0]);
            } catch (IOException e) {
                result = "second call failed (" + e.getMessage() + "), ";
            }
            Thread.sleep(i == 0 ? 800 : 0);
        }
        Stale stale = new Stale(name, result, pool.opened.get());
        log.accept(stale.toString());
        pool.close();
        return stale;
    }
}
