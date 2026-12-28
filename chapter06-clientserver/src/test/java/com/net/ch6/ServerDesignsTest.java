package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import org.junit.jupiter.api.Test;

class ServerDesignsTest {

    @Test
    void thereAreSixDesignsInTheOrderOfTheBook() {
        Map<String, java.util.concurrent.Executor> designs = ServerDesigns.designs(8);
        assertThat(designs.keySet()).containsExactly("iterative", "thread per client",
                "pool of 8, queue", "pool of 8, no queue", "virtual threads",
                "virtual, limit of 8");
        designs.values().forEach(e -> {
            if (e instanceof ExecutorService s) {
                s.shutdownNow();
            }
        });
    }

    @Test
    void iterativeServesOneClientAfterTheOther() throws Exception {
        var e = ServerDesigns.designs(4).get("iterative");
        // 4 clients x 2 requests x 40 ms: one after the other takes at least 320 ms
        ServerDesigns.Result r = ServerDesigns.load("iterative", e, 4, 2, 40);
        assertThat(r.served()).isEqualTo(4);
        assertThat(r.millis()).isGreaterThanOrEqualTo(300);
    }

    @Test
    void aThreadPerClientServesThemAllAtOnce() throws Exception {
        var e = ServerDesigns.designs(4).get("thread per client");
        ServerDesigns.Result r = ServerDesigns.load("thread per client", e, 12, 2, 40);
        assertThat(r.served()).isEqualTo(12);
        assertThat(r.millis()).isLessThan(12 * 2 * 40 / 2);      // far from sequential
    }

    @Test
    void aPoolWithAQueueServesEveryoneInRounds() throws Exception {
        var designs = ServerDesigns.designs(4);
        try {
            ServerDesigns.Result r = ServerDesigns.load("pool", designs.get("pool of 4, queue"),
                    12, 2, 60);
            assertThat(r.served()).isEqualTo(12);
            assertThat(r.refused()).isZero();
            assertThat(r.millis()).isGreaterThanOrEqualTo(3 * 2 * 60 - 40);   // three rounds
        } finally {
            ((ExecutorService) designs.get("pool of 4, queue")).shutdownNow();
        }
    }

    @Test
    void aPoolWithoutAQueueRefusesWhatDoesNotFit() throws Exception {
        var designs = ServerDesigns.designs(4);
        try {
            ServerDesigns.Result r = ServerDesigns.load("pool", designs.get("pool of 4, no queue"),
                    16, 5, 40);
            assertThat(r.served() + r.refused()).isEqualTo(16);
            assertThat(r.served()).isGreaterThanOrEqualTo(4);
            assertThat(r.refused()).isPositive();
        } finally {
            ((ExecutorService) designs.get("pool of 4, no queue")).shutdownNow();
        }
    }

    @Test
    void virtualThreadsServeEveryoneAndTheSemaphoreBringsTheLimitBack() throws Exception {
        var designs = ServerDesigns.designs(4);
        try {
            ServerDesigns.Result all = ServerDesigns.load("virtual",
                    designs.get("virtual threads"), 16, 5, 40);
            assertThat(all.served()).isEqualTo(16);
            ServerDesigns.Result limited = ServerDesigns.load("limited",
                    designs.get("virtual, limit of 4"), 16, 5, 40);
            assertThat(limited.served()).isGreaterThanOrEqualTo(4);
            assertThat(limited.refused()).isPositive();
        } finally {
            ((ExecutorService) designs.get("virtual threads")).shutdownNow();
        }
    }

    @Test
    void idleClientsOccupyAPoolButNotVirtualThreads() throws Exception {
        var designs = ServerDesigns.designs(3);
        try {
            long pool = ServerDesigns.waitBehindIdle(designs.get("pool of 3, queue"), 3, 400);
            long virtual = ServerDesigns.waitBehindIdle(designs.get("virtual threads"), 3, 400);
            assertThat(pool).isGreaterThanOrEqualTo(300);     // until the idle limit frees a thread
            assertThat(virtual).isLessThan(200);
        } finally {
            ((ExecutorService) designs.get("pool of 3, queue")).shutdownNow();
            ((ExecutorService) designs.get("virtual threads")).shutdownNow();
        }
    }

    @Test
    void runPrintsTheLinesOfTheBookInOrder() throws Exception {
        List<String> lines = new ArrayList<>();
        ServerDesigns.Findings f = ServerDesigns.run(3, 6, 1, 5, 250, lines::add);
        assertThat(f.load()).hasSize(6);
        assertThat(f.waitBehindIdle()).containsOnlyKeys("pool of 3, queue", "virtual threads");
        assertThat(lines).hasSize(1 + 6 + 1 + 2);
        assertThat(lines.getFirst()).isEqualTo("6 clients, 1 requests each, 5 ms per request");
        assertThat(lines.get(1)).startsWith("iterative").contains("6 clients served");
        assertThat(lines.get(7)).isEqualTo("3 idle clients are connected; a next one waits for");
    }

    @Test
    void resultLineHasTheFormatOfTheOutputListing() {
        assertThat(new ServerDesigns.Result("pool of 8, no queue", 68, 8, 24).toString())
                .isEqualTo("pool of 8, no queue       68 ms,  8 clients served, 24 refused");
    }
}
