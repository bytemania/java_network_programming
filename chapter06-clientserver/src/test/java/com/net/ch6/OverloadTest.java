package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.Test;

class OverloadTest {

    @Test
    void belowTheCapacityTheQueueMakesNoDifference() throws Exception {
        Overload.Row unlimited = Overload.run("unlimited", 200, 1, new LinkedBlockingQueue<>(), 20);
        Overload.Row bounded = Overload.run("16", 200, 1, new ArrayBlockingQueue<>(16), 20);
        for (Overload.Row r : List.of(unlimited, bounded)) {
            assertThat(r.answered()).isEqualTo(200);
            assertThat(r.busy()).isZero();
            assertThat(r.p99Millis()).isLessThan(250);
        }
    }

    @Test
    void aboveTheCapacityAnUnlimitedQueueAnswersEverythingButLate() throws Exception {
        Overload.Row r = Overload.run("unlimited", 800, 1, new LinkedBlockingQueue<>(), 20);
        assertThat(r.answered()).isEqualTo(800);
        assertThat(r.busy()).isZero();
        // 800 requests of 12 ms on four workers need 2.4 s; the median waits about half of it
        assertThat(r.medianMillis()).isGreaterThan(300);
        assertThat(r.p99Millis()).isGreaterThan(r.medianMillis());
    }

    @Test
    void aboveTheCapacityAQueueOfSixteenRefusesTheRestAndKeepsTheAnswersFast() throws Exception {
        Overload.Row r = Overload.run("16", 800, 1, new ArrayBlockingQueue<>(16), 20);
        assertThat(r.busy()).isPositive();
        assertThat(r.answered()).isPositive();
        assertThat(r.answered() + r.busy()).isEqualTo(800);
        // 16 waiting and 4 running tasks on 4 workers: five rounds of about 12 ms, with margin
        assertThat(r.p99Millis()).isLessThan(250);
    }

    @Test
    void theLengthOfTheQueueDecidesTheLongestDelay() throws Exception {
        Overload.Row unlimited = Overload.run("unlimited", 800, 1, new LinkedBlockingQueue<>(), 20);
        Overload.Row bounded = Overload.run("16", 800, 1, new ArrayBlockingQueue<>(16), 20);
        assertThat(bounded.p99Millis()).isLessThan(unlimited.p99Millis() / 3);
    }

    @Test
    void runPrintsTheTableOfTheBook() throws Exception {
        List<String> lines = new ArrayList<>();
        List<Overload.Row> rows = Overload.run(1, lines::add);
        assertThat(rows).extracting(Overload.Row::queue)
                .containsExactly("unlimited", "16", "unlimited", "16");
        assertThat(rows).extracting(Overload.Row::rate).containsExactly(200, 200, 800, 800);
        assertThat(lines).hasSize(2 + 4);
        assertThat(lines.get(0)).isEqualTo("4 workers, 10 ms per request, 1 seconds of load");
        assertThat(lines.get(1)).isEqualTo(
                "queue      requests/s  answered   busy     median       99 %");
    }

    @Test
    void aRowHasTheFormatOfTheOutputListing() {
        assertThat(new Overload.Row("16", 800, 683, 917, 59, 67).toString())
                .isEqualTo("16               800       683    917      59 ms      67 ms");
        assertThat(new Overload.Row("unlimited", 800, 1600, 0, 1452, 2888).toString())
                .isEqualTo("unlimited        800      1600      0    1452 ms    2888 ms");
    }
}
