package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The demo takes about five seconds, so it runs once for all the tests. */
class SyncPoolDemoTest {

    private static final List<String> LINES = new ArrayList<>();
    private static SyncPoolDemo.Findings findings;

    @BeforeAll
    static void runDemo() throws Exception {
        findings = SyncPoolDemo.run(LINES::add);
    }

    @Test
    void oneHundredCallsUseOneConnection() {
        assertThat(findings.opened100()).isEqualTo(1);
        assertThat(LINES.getFirst()).isEqualTo("100 calls: 1 connection opened");
    }

    @Test
    void theThirdBorrowerIsRefusedAfterAboutTheLimit() {
        assertThat(findings.thirdBorrower()).isEqualTo("no connection became free");
        assertThat(findings.thirdMillis()).isBetween(190L, 1_000L);
    }

    @Test
    void aLeaseGivenBackTwiceIsOneIdleConnectionAndDeadAfterwards() {
        assertThat(findings.idleAfterTwice()).isEqualTo(1);
        assertThat(findings.usedAfterwards()).isEqualTo("the connection was given back");
    }

    @Test
    void theLeakIsReportedWithTheNameOfTheThreadThatDidNotGiveBack() {
        assertThat(LINES).filteredOn(l -> l.contains("possible leak")).hasSize(1)
                .allMatch(l -> l.startsWith("  possible leak: borrowed by "));
    }

    @Test
    void theThreeAnswersToAServerThatClosesIdleConnections() {
        assertThat(findings.stale()).extracting(SyncPoolDemo.Stale::name)
                .containsExactly("  no test", "  ping after 300 ms idle",
                        "  at most 400 ms idle");
        var noTest = findings.stale().get(0);
        assertThat(noTest.result()).startsWith("second call failed (");
        assertThat(noTest.opened()).isEqualTo(1);
        for (var s : findings.stale().subList(1, 3)) {
            assertThat(s.result()).isEqualTo("both calls answered, ");
            assertThat(s.opened()).isEqualTo(2);
        }
    }

    @Test
    void aShortLifetimeReplacesConnections() {
        assertThat(findings.lifetimeOpened()).isBetween(2, 5);      // 3 in the book
    }

    @Test
    void aTimeoutLeavesTheConnectionUnusable() {
        assertThat(findings.timeoutMessage()).isEqualTo("Read timed out");
        assertThat(findings.timeoutUsable()).isFalse();
    }

    @Test
    void oneConnectionPerUserKeepsTheIdentity() {
        assertThat(findings.alice()).isEqualTo("alice");
        assertThat(findings.bob()).isEqualTo("bob");
        assertThat(LINES.getLast()).isEqualTo("one pool per user: alice, bob");
    }

    @Test
    void staleLineHasTheFormatOfTheOutputListing() {
        assertThat(new SyncPoolDemo.Stale("  no test",
                "second call failed (closed by the server), ", 1).toString())
                .isEqualTo("  no test                second call failed (closed by the server), 1 opened");
    }
}
