package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.Pipe;
import java.nio.channels.SelectionKey;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EventLoopTest {

    private final List<String> errors = Collections.synchronizedList(new ArrayList<>());
    private EventLoop loop;

    @BeforeEach
    void start() throws IOException {
        loop = new EventLoop("test-loop", errors::add);
    }

    @AfterEach
    void stop() {
        loop.stop();
    }

    /** Runs a task in the loop and waits for its result. */
    private <T> T inLoop(java.util.concurrent.Callable<T> task) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        loop.execute(() -> {
            try {
                result.complete(task.call());
            } catch (Exception e) {
                result.completeExceptionally(e);
            }
        });
        return result.get(5, TimeUnit.SECONDS);
    }

    @Test
    void tasksFromAnyThreadRunInTheLoopThread() throws Exception {
        assertThat(inLoop(() -> Thread.currentThread().getName())).isEqualTo("test-loop");
        assertThat(inLoop(() -> Thread.currentThread().isDaemon())).isTrue();
    }

    @Test
    void tasksRunInTheOrderInWhichTheyWereGiven() throws Exception {
        List<Integer> order = new ArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        for (int i = 0; i < 100; i++) {
            int n = i;
            loop.execute(() -> order.add(n));
        }
        loop.execute(done::countDown);
        assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(order).isEqualTo(java.util.stream.IntStream.range(0, 100).boxed().toList());
    }

    @Test
    void aWakeupBringsTheLoopOutOfASelectThatWouldWaitForEver() throws Exception {
        Thread.sleep(100);                       // the loop is blocked in select, with no timer
        long start = System.nanoTime();
        inLoop(() -> null);
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(500);
    }

    @Test
    void aTaskThatAddsATaskDoesNotRunItInTheSameRound() throws Exception {
        List<String> order = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch done = new CountDownLatch(1);
        // both are queued before the loop looks: A, then C; A adds B
        inLoop(() -> {
            loop.execute(() -> {
                order.add("A");
                loop.execute(() -> {
                    order.add("B");
                    done.countDown();            // B is last: the latch must wait for it
                });
            });
            loop.execute(() -> order.add("C"));
            return null;
        });
        assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(order).containsExactly("A", "C", "B");
    }

    @Test
    void timersRunInTheOrderOfTheirTimeNotOfTheirCreation() throws Exception {
        List<String> order = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch done = new CountDownLatch(3);
        long start = System.nanoTime();
        List<Long> at = Collections.synchronizedList(new ArrayList<>());
        inLoop(() -> {
            for (var t : new Object[][] {{"slow", 300}, {"fast", 50}, {"middle", 150}}) {
                loop.after((int) t[1], () -> {
                    order.add((String) t[0]);
                    at.add((System.nanoTime() - start) / 1_000_000);
                    done.countDown();
                });
            }
            return null;
        });
        assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(order).containsExactly("fast", "middle", "slow");
        assertThat(at.get(0)).isBetween(45L, 140L);
        assertThat(at.get(1)).isBetween(145L, 250L);
        assertThat(at.get(2)).isBetween(295L, 450L);
    }

    @Test
    void aTimerSetWhileAnotherIsWaitingShortensTheWait() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        long start = System.nanoTime();
        inLoop(() -> {
            loop.after(5_000, () -> { });
            return null;
        });
        Thread.sleep(50);                        // the loop now waits for 5 s
        inLoop(() -> {
            loop.after(50, done::countDown);
            return null;
        });
        assertThat(done.await(2, TimeUnit.SECONDS)).isTrue();
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(1_500);
    }

    @Test
    void aTaskThatThrowsIsReportedAndTheLoopGoesOn() throws Exception {
        loop.execute(() -> {
            throw new IllegalStateException("boom");
        });
        assertThat(inLoop(() -> "still here")).isEqualTo("still here");
        assertThat(errors).containsExactly("task failed: java.lang.IllegalStateException: boom");
    }

    @Test
    void aTimerThatThrowsIsReportedToo() throws Exception {
        inLoop(() -> {
            loop.after(10, () -> {
                throw new IllegalArgumentException("late boom");
            });
            return null;
        });
        Thread.sleep(200);
        assertThat(inLoop(() -> 1)).isEqualTo(1);
        assertThat(errors).containsExactly(
                "task failed: java.lang.IllegalArgumentException: late boom");
    }

    /** A handler that writes down what happens to it. */
    private static final class Recorder implements EventLoop.Handler {
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch seen = new CountDownLatch(1);
        final boolean fail;

        Recorder(boolean fail) {
            this.fail = fail;
        }

        @Override
        public void ready(SelectionKey key) throws IOException {
            events.add("ready in " + Thread.currentThread().getName());
            Pipe.SourceChannel source = (Pipe.SourceChannel) key.channel();
            source.read(ByteBuffer.allocate(16));
            seen.countDown();
            if (fail) {
                throw new IOException("handler failed");
            }
        }

        @Override
        public void failed(Exception e) {
            events.add("failed: " + e.getMessage());
            seen.countDown();
        }
    }

    private Pipe.SinkChannel register(Recorder handler) throws Exception {
        Pipe pipe = Pipe.open();
        pipe.source().configureBlocking(false);
        inLoop(() -> pipe.source().register(loop.selector, SelectionKey.OP_READ, handler));
        return pipe.sink();
    }

    @Test
    void aReadyKeyCallsItsHandlerInTheLoop() throws Exception {
        Recorder handler = new Recorder(false);
        register(handler).write(ByteBuffer.wrap(new byte[] {1}));
        assertThat(handler.seen.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(handler.events).containsExactly("ready in test-loop");
    }

    @Test
    void anExceptionOfTheHandlerGoesToItsFailedMethod() throws Exception {
        Recorder handler = new Recorder(true);
        register(handler).write(ByteBuffer.wrap(new byte[] {1}));
        assertThat(handler.seen.await(5, TimeUnit.SECONDS)).isTrue();
        Thread.sleep(100);
        assertThat(handler.events).containsExactly("ready in test-loop",
                "failed: handler failed");
    }

    @Test
    void aRuntimeExceptionOfTheHandlerGoesToFailedToo() throws Exception {
        CountDownLatch failed = new CountDownLatch(1);
        List<String> messages = Collections.synchronizedList(new ArrayList<>());
        Pipe pipe = Pipe.open();
        pipe.source().configureBlocking(false);
        inLoop(() -> pipe.source().register(loop.selector, SelectionKey.OP_READ,
                new EventLoop.Handler() {
                    @Override
                    public void ready(SelectionKey key) throws IOException {
                        ((Pipe.SourceChannel) key.channel()).read(ByteBuffer.allocate(16));
                        throw new UnsupportedOperationException("not today");
                    }

                    @Override
                    public void failed(Exception e) {
                        messages.add(e.getMessage());
                        failed.countDown();
                    }
                }));
        pipe.sink().write(ByteBuffer.wrap(new byte[] {1}));
        assertThat(failed.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(messages).containsExactly("not today");
    }

    @Test
    void everyLoopHasItsOwnPoolOfBuffersForWholeFrames() throws Exception {
        ByteBuffer b = loop.buffers.take();
        assertThat(b.capacity()).isEqualTo(Frame.MAX_SIZE);
        assertThat(b.isDirect()).isTrue();
        loop.buffers.give(b);
        EventLoop other = new EventLoop("other", _ -> { });
        try {
            assertThat(other.buffers).isNotSameAs(loop.buffers);
        } finally {
            other.stop();
        }
    }

    @Test
    void stopEndsTheThreadAndClosesTheSelector() throws Exception {
        assertThat(loop.selector.isOpen()).isTrue();
        loop.stop();
        long end = System.nanoTime() + 2_000_000_000L;
        while (loop.selector.isOpen() && System.nanoTime() < end) {
            Thread.sleep(10);
        }
        assertThat(loop.selector.isOpen()).isFalse();
    }
}
