package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class LoadTest {

    @Test
    void everyMessageIsSentAndAnswered() throws Exception {
        AtomicInteger work = new AtomicInteger();
        BlockingEcho server =
                new BlockingEcho(Thread.ofVirtual().factory(), work::incrementAndGet);
        try (var _ = server.listener) {
            Load load = new Load(server.listener.getLocalPort(), 10, 500, 2);
            assertThat(load.lost()).isZero();
            assertThat(work.get()).isEqualTo(1_000);            // rate times seconds
            assertThat(load.percentile(0.1)).isPositive();
            assertThat(load.percentile(50)).isLessThanOrEqualTo(load.percentile(99));
            assertThat(load.percentile(99)).isLessThanOrEqualTo(load.percentile(100));
        }
    }

    @Test
    void theConnectionsAreAllUsed() throws Exception {
        Set<Thread> workers = ConcurrentHashMap.newKeySet();    // one for each connection
        BlockingEcho server = new BlockingEcho(Thread.ofVirtual().factory(),
                () -> workers.add(Thread.currentThread()));
        try (var _ = server.listener) {
            new Load(server.listener.getLocalPort(), 7, 100, 1);
            assertThat(workers).hasSize(7);
        }
    }

    @Test
    void theAnswerTimeIncludesTheWaitBehindEarlierMessages() throws Exception {
        // 100 messages per second on one connection, but the server needs 20 ms for each:
        // the queue grows, and the last message waits about a second.
        BlockingEcho server = new BlockingEcho(Thread.ofVirtual().factory(), () -> {
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        });
        try (var _ = server.listener) {
            Load load = new Load(server.listener.getLocalPort(), 1, 100, 1);
            assertThat(load.lost()).isZero();
            assertThat(load.percentile(100)).isGreaterThan(500);
        }
    }

    @Test
    void messagesWithoutAnAnswerAreCountedAsLostAfterTenSeconds() throws Exception {
        // The listener never accepts: the system takes the connection, and nobody answers.
        try (var silent = new ServerSocket(0, 10, InetAddress.getLoopbackAddress())) {
            long start = System.nanoTime();
            Load load = new Load(silent.getLocalPort(), 1, 50, 1);
            assertThat(load.lost()).isEqualTo(50);
            assertThat(System.nanoTime() - start).isGreaterThan(10_000_000_000L);
            assertThat(load.percentile(100)).isZero();          // a lost message holds 0
        }
    }
}
