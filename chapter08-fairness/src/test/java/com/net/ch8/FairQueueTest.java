package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class FairQueueTest {

    private static List<String> take(FairQueue<String> queue, int n)
            throws InterruptedException {
        List<String> items = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            items.add(queue.take());
        }
        return items;
    }

    @Test
    void theClientsTakeTurnsAndEachLineKeepsItsOrder() throws InterruptedException {
        FairQueue<String> queue = new FairQueue<>(10);
        for (String item : List.of("g1", "g2", "g3", "g4")) {
            queue.offer("greedy", item);
        }
        queue.offer("a", "a1");
        queue.offer("b", "b1");
        queue.offer("b", "b2");
        assertThat(take(queue, 7))
                .containsExactly("g1", "a1", "b1", "g2", "b2", "g3", "g4");
    }

    @Test
    void theLimitCountsForEachLine() {
        FairQueue<String> queue = new FairQueue<>(2);
        assertThat(queue.offer("greedy", "1")).isTrue();
        assertThat(queue.offer("greedy", "2")).isTrue();
        assertThat(queue.offer("greedy", "3")).isFalse();
        assertThat(queue.offer("polite", "1")).isTrue();
    }

    @Test
    void aLineNeedsAtLeastOnePlace() {
        assertThatThrownBy(() -> new FairQueue<String>(0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void takingMakesRoomInTheLine() throws InterruptedException {
        FairQueue<String> queue = new FairQueue<>(1);
        queue.offer("a", "1");
        assertThat(queue.offer("a", "2")).isFalse();
        queue.take();
        assertThat(queue.offer("a", "2")).isTrue();
    }

    @Test
    void aClientWithAnEmptyLineStartsAtTheEndAgain() throws InterruptedException {
        FairQueue<String> queue = new FairQueue<>(10);
        queue.offer("a", "a1");
        queue.take();                                // the line of "a" is removed
        queue.offer("b", "b1");
        queue.offer("a", "a2");
        assertThat(take(queue, 2)).containsExactly("b1", "a2");
    }

    @Test
    void takeWaitsUntilSomethingIsOffered() throws Exception {
        FairQueue<String> queue = new FairQueue<>(10);
        CompletableFuture<String> taken = new CompletableFuture<>();
        Thread worker = Thread.ofVirtual().start(() -> {
            try {
                taken.complete(queue.take());
            } catch (InterruptedException e) {
                taken.completeExceptionally(e);
            }
        });
        while (worker.getState() != Thread.State.WAITING) {
            Thread.sleep(1);
        }
        assertThat(taken).isNotDone();
        queue.offer("a", "a1");
        assertThat(taken.get(5, TimeUnit.SECONDS)).isEqualTo("a1");
    }
}
