package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;

class PoolSizingTest {

    @Test
    void workHashesTheGivenNumberOfBlocks() throws Exception {
        assertThat(HexFormat.of().formatHex(PoolSizing.work(0)))
                .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
        assertThat(PoolSizing.work(3)).isEqualTo(PoolSizing.work(3)).isNotEqualTo(PoolSizing.work(4));
    }

    @Test
    void calibrateGivesAPositiveNumberOfRounds() throws Exception {
        assertThat(PoolSizing.calibrate()).isPositive();
    }

    @Test
    void theEstimateOfTheBook() {
        assertThat(PoolSizing.estimate(8, 2, 8)).isEqualTo(40);     // 8 x (1 + 8/2)
        assertThat(PoolSizing.estimate(8, 2, 0)).isEqualTo(8);      // only computing: the cores
        assertThat(PoolSizing.estimate(8, 1, 9)).isEqualTo(80);
    }

    @Test
    void waitingTasksNeedAsManyThreadsAsTasksToRunAtOnce() throws Exception {
        // 40 tasks of 30 ms: 4 threads need 10 rounds, 40 threads one, virtual threads one
        long four = PoolSizing.time(4, 40, 0, 30);
        long forty = PoolSizing.time(40, 40, 0, 30);
        long virtual = PoolSizing.time(0, 40, 0, 30);
        assertThat(four).isGreaterThanOrEqualTo(10 * 30 - 20);
        assertThat(forty).isLessThan(four / 3);
        assertThat(virtual).isLessThan(four / 3);
    }

    @Test
    void aWaitingTaskTakesAtLeastItsWait() throws Exception {
        assertThat(PoolSizing.time(1, 3, 0, 40)).isGreaterThanOrEqualTo(3 * 40 - 5);
    }

    @Test
    void theLabelOfSizeZeroIsVirtual() {
        assertThat(new PoolSizing.Row(0, 1, 2, 3).label()).isEqualTo("virtual, no limit");
        assertThat(new PoolSizing.Row(40, 1, 2, 3).label()).isEqualTo("40");
    }

    @Test
    void aRowHasTheFormatOfTheOutputListing() {
        assertThat(new PoolSizing.Row(4, 248, 1272, 1201).toString())
                .isEqualTo("4                         248 ms       1272 ms       1201 ms");
        assertThat(new PoolSizing.Row(0, 139, 15, 141).toString())
                .isEqualTo("virtual, no limit         139 ms         15 ms        141 ms");
    }

    @Test
    void runPrintsTheHeaderAndOneLinePerSize() throws Exception {
        List<String> lines = new ArrayList<>();
        PoolSizing.Findings f = PoolSizing.run(new int[] {2, 0}, 8, 10, 8, lines::add);
        assertThat(f.cores()).isEqualTo(Runtime.getRuntime().availableProcessors());
        assertThat(f.rounds()).isPositive();
        assertThat(f.rows()).extracting(PoolSizing.Row::size).containsExactly(2, 0);
        assertThat(lines).hasSize(4);
        assertThat(lines.get(0)).endsWith(" processors, 8 tasks");
        assertThat(lines.get(1)).isEqualTo(
                "threads                2 ms work    10 ms wait      2 + 8 ms");
        assertThat(lines.get(3)).startsWith("virtual, no limit");
    }
}
