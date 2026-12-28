package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class PoolGrowthTest {

    private static List<String> lines(List<PoolGrowth.Step> steps) {
        return steps.stream().map(PoolGrowth.Step::toString).toList();
    }

    @Test
    void aBoundedQueueIsFilledBeforeTheMaximumIsUsed() {
        var steps = PoolGrowth.fill(new ThreadPoolExecutor(2, 4, 10, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(3)), 8, _ -> { });
        assertThat(lines(steps)).containsExactly(
                "  task 1: threads 1, queued 0",
                "  task 2: threads 2, queued 0",
                "  task 3: threads 2, queued 1",
                "  task 4: threads 2, queued 2",
                "  task 5: threads 2, queued 3",
                "  task 6: threads 3, queued 3",
                "  task 7: threads 4, queued 3",
                "  task 8: threads 4, queued 3  rejected");
    }

    @Test
    void anUnboundedQueueMeansThePoolNeverGrowsBeyondTheCore() {
        var steps = PoolGrowth.fill(new ThreadPoolExecutor(2, 4, 10, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>()), 8, _ -> { });
        assertThat(steps).allSatisfy(s -> {
            assertThat(s.threads()).isLessThanOrEqualTo(2);
            assertThat(s.rejected()).isFalse();
        });
        assertThat(steps.getLast().queued()).isEqualTo(6);
    }

    @Test
    void fillLogsEveryStepAndStopsThePool() {
        List<String> log = new ArrayList<>();
        var pool = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1));
        PoolGrowth.fill(pool, 3, log::add);
        assertThat(log).hasSize(3);
        assertThat(log.getLast()).endsWith("rejected");
        assertThat(pool.isTerminated()).isTrue();
    }

    @Test
    void theFourPoliciesDoWhatTable6_1Says() {
        assertThat(PoolGrowth.policy("AbortPolicy", new ThreadPoolExecutor.AbortPolicy()))
                .isEqualTo("  AbortPolicy          C rejected, B in the pool");
        assertThat(PoolGrowth.policy("CallerRunsPolicy", new ThreadPoolExecutor.CallerRunsPolicy()))
                .isEqualTo("  CallerRunsPolicy     C in the caller, B in the pool");
        assertThat(PoolGrowth.policy("DiscardPolicy", new ThreadPoolExecutor.DiscardPolicy()))
                .isEqualTo("  DiscardPolicy        B in the pool");
        assertThat(PoolGrowth.policy("DiscardOldestPolicy",
                new ThreadPoolExecutor.DiscardOldestPolicy()))
                .isEqualTo("  DiscardOldestPolicy  C in the pool");
    }

    @Test
    void aPoolOfOneThreadCannotWaitForItself() throws Exception {
        PoolGrowth.Traps t = PoolGrowth.traps(200, _ -> { });
        assertThat(t.nested()).isEqualTo("waits for a task that waits for its thread");
    }

    @Test
    void threadsRememberThreadLocalsAndSubmitHidesExceptions() throws Exception {
        PoolGrowth.Traps t = PoolGrowth.traps(100, _ -> { });
        assertThat(t.user()).isEqualTo("alice");
        assertThat(t.lost()).isEqualTo(Future.State.FAILED);
    }

    @Test
    void runPrintsTheOutputListingOfTheBook() throws Exception {
        List<String> lines = new ArrayList<>();
        PoolGrowth.Findings f = PoolGrowth.run(100, lines::add);
        assertThat(f.bounded()).hasSize(8);
        assertThat(f.unbounded()).hasSize(8);
        assertThat(f.policies()).hasSize(4);
        assertThat(lines).hasSize(1 + 8 + 1 + 8 + 1 + 4 + 3);
        assertThat(lines.getFirst()).isEqualTo("core 2, maximum 4, queue of 3");
        assertThat(lines).contains("one thread, queue of 1, three tasks",
                "a task that threw: FAILED, and nothing was printed",
                "the next task finds the user alice");
    }
}
