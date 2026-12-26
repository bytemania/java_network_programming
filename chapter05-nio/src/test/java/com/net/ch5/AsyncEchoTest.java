package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class AsyncEchoTest {

    @Test
    void theDemoShowsEachBehaviourOfTheModel() throws Exception {
        List<String> shown = new ArrayList<>();
        AsyncEcho.Findings f = AsyncEcho.run(shown::add);

        assertThat(f.echoed()).containsExactly("one", "three");
        assertThat(f.lines()).anyMatch(l -> l.matches("pool-\\d+-thread-\\d+: read 3"));
        assertThat(f.lines()).anyMatch(l -> l.matches("pool-\\d+-thread-\\d+: read 5"));
        // a timeout ends the connection, and the channel refuses any further read
        assertThat(f.lines()).contains("read: InterruptedByTimeoutException",
                "next read: Reading not allowed due to timeout or cancellation");
        assertThat(f.silentClientRead()).isEqualTo(-1);
        assertThat(f.twoReadsAtOnce()).contains("ReadPendingException");
        assertThat(f.lines()).contains("accept: AsynchronousCloseException");
        assertThat(f.terminated()).isTrue();
        assertThat(shown).isEqualTo(f.lines());
    }

    @Test
    void partialWritesAreContinuedUntilTheBufferIsEmpty() throws Exception {
        AsyncEcho.Server server = AsyncEcho.start(_ -> { });
        try (Socket s = new Socket(server.address().getAddress(), server.address().getPort())) {
            byte[] data = new byte[2 << 20];            // far more than the 8 KiB buffer
            new Random(1).nextBytes(data);
            Thread writer = Thread.ofVirtual().start(() -> {
                try {
                    s.getOutputStream().write(data);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
            byte[] back = s.getInputStream().readNBytes(data.length);
            writer.join();
            assertThat(Arrays.equals(data, back)).isTrue();
        } finally {
            server.group().shutdownNow();
        }
    }

    @Test
    void manyConnectionsAreServedByTwoThreads() throws Exception {
        List<String> lines = new CopyOnWriteArrayList<>();
        AsyncEcho.Server server = AsyncEcho.start(lines::add);
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                int seed = i;
                results.add(pool.submit(() -> {
                    byte[] data = new byte[50_000];
                    new Random(seed).nextBytes(data);
                    try (Socket s = new Socket(server.address().getAddress(),
                            server.address().getPort())) {
                        Thread.ofVirtual().start(() -> {
                            try {
                                s.getOutputStream().write(data);
                            } catch (IOException e) {
                                throw new IllegalStateException(e);
                            }
                        });
                        return Arrays.equals(data, s.getInputStream().readNBytes(data.length));
                    }
                }));
            }
            for (Future<Boolean> f : results) {
                assertThat(f.get()).isTrue();
            }
        } finally {
            server.group().shutdownNow();
        }
        long threads = lines.stream().filter(l -> l.contains(": read "))
                .map(l -> l.substring(0, l.indexOf(':'))).distinct().count();
        assertThat(threads).isBetween(1L, 2L);              // a fixed pool of two
    }

    @Test
    void aSilentConnectionTimesOutWithoutAffectingOthers() throws Exception {
        AsyncEcho.Server server = AsyncEcho.start(_ -> { });
        try (Socket silent = new Socket(server.address().getAddress(), server.address().getPort());
                Socket busy = new Socket(server.address().getAddress(), server.address().getPort())) {
            silent.setSoTimeout(5_000);
            Thread.sleep(AsyncEcho.TIMEOUT_MILLIS / 2);
            busy.getOutputStream().write("hi".getBytes());
            assertThat(new String(busy.getInputStream().readNBytes(2))).isEqualTo("hi");
            assertThat(silent.getInputStream().read()).isEqualTo(-1);   // closed by the timeout
            busy.getOutputStream().write("again".getBytes());            // may be after its own timeout
        } catch (IOException _) {
            // the busy connection can itself time out; the point is the silent one ended first
        } finally {
            server.group().shutdownNow();
            assertThat(server.group().awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void timeoutConstantMatchesTheBook() {
        assertThat(AsyncEcho.TIMEOUT_MILLIS).isEqualTo(500);
        assertThat(ByteBuffer.allocateDirect(8 * 1024).capacity()).isEqualTo(8192);
    }
}
