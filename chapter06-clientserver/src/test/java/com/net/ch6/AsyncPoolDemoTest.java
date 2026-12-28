package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The demo takes about three seconds, so it runs once for all the tests. */
class AsyncPoolDemoTest {

    private static final List<String> LINES = new ArrayList<>();
    private static AsyncPoolDemo.Findings findings;

    @BeforeAll
    static void runDemo() throws Exception {
        findings = AsyncPoolDemo.run(LINES::add);
    }

    @Test
    void oneThreadStartsFourHundredCallsAtOnceAndEightConnectionsWorkThemOff() {
        assertThat(findings.startedMillis()).isLessThan(500);      // 3 ms in the book
        assertThat(findings.opened()).isBetween(1, 8);
        // 400 calls of ~12 ms on at most 8 connections need at least 400 x 10 / 8 = 500 ms
        assertThat(findings.answeredMillis()).isGreaterThanOrEqualTo(450);
        assertThat(LINES.getFirst()).startsWith("400 calls started after ")
                .endsWith(" connections");
    }

    @Test
    void afterTheServerClosedTheIdleConnectionsTheNextCallOpensANewOneWithoutAPing() {
        assertThat(findings.openedAfterClose()).isEqualTo(findings.opened() + 1);
    }

    @Test
    void aCancelledBorrowerPassesTheConnectionOnAndTheQueueHasALimit() {
        assertThat(findings.borrowers()).containsExactly(
                "  borrower 2: CancellationException",
                "  borrower 3: got a connection",
                "  borrower 4: too many are waiting");
    }

    @Test
    void aFastAnswerOvertakesASlowOneOnTheSameConnection() {
        assertThat(findings.order()).isEqualTo(" fast slow");
    }

    @Test
    void thenApplyRunsInTheLoopAndThenApplyAsyncInOurOwnExecutor() {
        assertThat(findings.thenApplyThread()).isEqualTo("client-loop");
        assertThat(findings.thenApplyAsyncThread()).matches("pool-\\d+-thread-\\d+");
    }

    @Test
    void waitingInACallbackOfTheLoopWaitsForItself() {
        assertThat(findings.waitingInCallback()).isEqualTo("TimeoutException");
    }

    @Test
    void theOutputHasTheNineLinesOfTheBook() {
        assertThat(LINES).hasSize(9);
        assertThat(LINES.get(1)).startsWith("after the server closed them: answered, ")
                .endsWith(" opened");
        assertThat(LINES.get(8)).isEqualTo("waiting in a callback: TimeoutException");
    }

    @Test
    void outcomeNamesWhatHappenedToAFuture() throws Exception {
        assertThat(AsyncPoolDemo.outcome(CompletableFuture.completedFuture(1)))
                .isEqualTo("got a connection");
        assertThat(AsyncPoolDemo.outcome(CompletableFuture.failedFuture(
                new java.io.IOException("broken")))).isEqualTo("broken");
        CompletableFuture<Object> cancelled = new CompletableFuture<>();
        cancelled.cancel(true);
        assertThat(AsyncPoolDemo.outcome(cancelled)).isEqualTo("CancellationException");
    }
}
