package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The demo takes about six seconds, so it runs once (scaled down) for all the tests. */
class GracefulStopTest {

    private static final long LIMIT = 800;
    private static final List<String> LINES = new ArrayList<>();
    private static List<GracefulStop.Result> results;

    @BeforeAll
    static void runDemo() throws Exception {
        results = GracefulStop.run(Duration.ofMillis(LIMIT), 3_000, 300, 250, LINES::add);
    }

    private static GracefulStop.Result result(String prefix) {
        return results.stream().filter(r -> r.name().startsWith(prefix)).findFirst().orElseThrow();
    }

    @Test
    void thereAreThreeStopsInTheOrderOfTheBook() {
        assertThat(results).extracting(GracefulStop.Result::name)
                .containsExactly("blocking server", "async server", "without waiting");
        assertThat(LINES).hasSize(6);
    }

    @Test
    void bothServersDeliverAllAnswersThatCanBeReadyAndCutTheLongRequest() {
        for (String name : List.of("blocking", "async")) {
            GracefulStop.Result r = result(name);
            assertThat(r.answered()).as(name).isEqualTo(50);
            assertThat(r.failed()).as(name).isEqualTo(1);
            assertThat(r.cut()).as(name).isEqualTo(1);
            // the stop waits for the limit, because one request does not finish
            assertThat(r.stopMillis()).as(name).isBetween(LIMIT - 50, LIMIT + 700);
        }
    }

    @Test
    void theIdleClientIsClosedAndNewClientsAreRefusedByTheKernel() {
        for (GracefulStop.Result r : results) {
            assertThat(r.idleAlive()).as(r.name()).isFalse();
            assertThat(r.newClient()).as(r.name()).isEqualTo("ConnectException");
        }
    }

    @Test
    void stoppingWithoutWaitingLosesEveryRequestAtOnce() {
        GracefulStop.Result r = result("without");
        assertThat(r.answered()).isZero();
        assertThat(r.failed()).isEqualTo(51);
        assertThat(r.cut()).isGreaterThanOrEqualTo(51);       // 51 in the book; the idle one may count
        assertThat(r.stopMillis()).isLessThan(300);
    }

    @Test
    void theLinesHaveTheFormatOfTheOutputListing() {
        GracefulStop.Result r = new GracefulStop.Result("blocking server", 1017, 1, 50, 1,
                false, "ConnectException");
        assertThat(r.stopLine())
                .isEqualTo("blocking server  stopped after 1017 ms, connections cut: 1");
        assertThat(r.clientLine()).isEqualTo(
                "  50 answered, 1 failed; idle client alive: false; new client: ConnectException");
        assertThat(new GracefulStop.Result("without waiting", 7, 51, 0, 51, false,
                "ConnectException").stopLine())
                .isEqualTo("without waiting  stopped after    7 ms, connections cut: 51");
    }
}
