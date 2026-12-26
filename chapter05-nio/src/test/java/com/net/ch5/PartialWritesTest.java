package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PartialWritesTest {

    private static final int SIZE = PartialWrites.SIZE;
    private static List<PartialWrites.Result> results;
    private static final List<String> LINES = new ArrayList<>();

    @BeforeAll
    static void runAll() throws Exception {
        results = PartialWrites.runAll(SIZE, 200, LINES::add);
    }

    private static PartialWrites.Result named(String name) {
        return results.stream().filter(r -> r.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void writingOnceLosesDataWithoutAnException() {
        PartialWrites.Result r = named("write once");
        assertThat(r.writes()).isEqualTo(1);
        assertThat(r.arrived()).isPositive().isLessThan(SIZE);
    }

    @Test
    void loopingUntilDoneIsCorrectButSpins() {
        PartialWrites.Result r = named("loop until done");
        assertThat(r.arrived()).isEqualTo(SIZE);
        assertThat(r.useless()).isGreaterThan(r.writes() / 2);
    }

    @Test
    void opWriteWhileNeededIsCorrectAndQuiet() {
        PartialWrites.Result r = named("OP_WRITE while needed");
        assertThat(r.arrived()).isEqualTo(SIZE);
        assertThat(r.useless()).isLessThanOrEqualTo(5);
        assertThat(r.writes()).isLessThan(named("loop until done").writes());
    }

    @Test
    void opWriteForEverTransfersEverythingThenWakesForNothing() {
        PartialWrites.Result r = named("OP_WRITE for ever");
        assertThat(r.arrived()).isEqualTo(SIZE);
        assertThat(r.useless()).isGreaterThan(1_000);
    }

    @Test
    void everyVariantReportedALine() {
        assertThat(results).hasSize(4);
        assertThat(LINES).hasSize(4).allMatch(l -> l.contains("bytes arrived"));
    }
}
