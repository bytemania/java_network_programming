package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ClientsTest {

    // 400 quick calls and 160 calls of 10 ms; the demo needs about two seconds
    private static final int FAST = 400, SLOW = 160;
    private static final List<String> LINES = new ArrayList<>();
    private static List<Clients.Row> rows;

    @BeforeAll
    static void runDemo() throws Exception {
        rows = Clients.run(FAST, SLOW, 10, LINES::add);
    }

    private static Clients.Row row(String prefix) {
        return rows.stream().filter(r -> r.way().startsWith(prefix)).findFirst().orElseThrow();
    }

    @Test
    void thereAreFourWaysInOrderAndTheHeader() {
        assertThat(rows).extracting(Clients.Row::way).containsExactly("1 new connection",
                "2 blocking pool of 8", "3 async pool of 8", "4 one connection");
        assertThat(LINES).hasSize(5);
        assertThat(LINES.getFirst()).isEqualTo(
                "                           400 x 0 ms    160 x 10 ms  connections");
    }

    @Test
    void theConnectionsUsedAreCounted() {
        assertThat(row("1").connections()).isEqualTo(FAST + SLOW);   // one for each call
        assertThat(row("2").connections()).isBetween(1, 8);
        assertThat(row("3").connections()).isBetween(1, 8);
        assertThat(row("4").connections()).isEqualTo(1);
    }

    @Test
    void whenTheServerNeedsTimeThePoolOfEightIsABrake() {
        // 160 calls of ~12 ms on 8 connections: at least 160 x 10 / 8 = 200 ms
        assertThat(row("2").slowMillis()).isGreaterThanOrEqualTo(180);
        assertThat(row("3").slowMillis()).isGreaterThanOrEqualTo(180);
        // 64 in progress on one connection, or on a new connection each: a third of that
        assertThat(row("4").slowMillis()).isLessThan(row("3").slowMillis() / 2);
        assertThat(row("1").slowMillis()).isLessThan(row("3").slowMillis());
    }

    @Test
    void whenTheServerAnswersAtOnceANewConnectionForEachCallCostsMore() {
        assertThat(row("4").fastMillis()).isLessThan(row("1").fastMillis());
    }

    @Test
    void rowsHaveTheFormatOfTheOutputListing() {
        assertThat(new Clients.Row("1 new connection", 495, 209, 5000).toString())
                .isEqualTo("1 new connection               495 ms         209 ms         5000");
        assertThat(new Clients.Row("4 one connection", 47, 194, 1).toString())
                .isEqualTo("4 one connection                47 ms         194 ms            1");
    }

    @Test
    void timeNeverHasMoreThan64CallsInProgressAndWaitsForAll() throws Exception {
        AtomicInteger now = new AtomicInteger(), max = new AtomicInteger(), done = new AtomicInteger();
        try (ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor()) {
            long millis = Clients.time(500, () -> {
                int n = now.incrementAndGet();
                max.accumulateAndGet(n, Math::max);
                return Clients.blocking(threads, () -> {
                    Thread.sleep(5);
                    now.decrementAndGet();
                    done.incrementAndGet();
                    return new Frame(1, Frame.OK, new byte[0]);
                });
            });
            assertThat(millis).isPositive();
        }
        assertThat(done.get()).isEqualTo(500);                // time returned after the last
        assertThat(max.get()).isEqualTo(64);
    }

    @Test
    void timeFailsIfACallFailsOrAnswersNotOk() {
        assertThatThrownBy(() -> Clients.time(10, () -> CompletableFuture.completedFuture(
                new Frame(1, Frame.BUSY, new byte[0]))))
                .isInstanceOf(IllegalStateException.class).hasMessage("10 calls failed");
        assertThatThrownBy(() -> Clients.time(5, () -> CompletableFuture.failedFuture(
                new IOException("down"))))
                .isInstanceOf(IllegalStateException.class).hasMessage("5 calls failed");
    }

    @Test
    void blockingWrapsAnExceptionOfTheCall() throws Exception {
        try (ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<Frame> f = Clients.blocking(threads, () -> {
                throw new IOException("no server");
            });
            assertThatThrownBy(() -> f.get()).hasRootCauseMessage("no server");
            assertThat(f.isCompletedExceptionally()).isTrue();
            assertThat(new CompletionException(new IOException()).getCause())
                    .isInstanceOf(IOException.class);
        }
    }
}
