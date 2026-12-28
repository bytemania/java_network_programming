package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class BufferPoolTest {

    @Test
    void lendsEmptyDirectBuffersOfTheGivenSize() {
        BufferPool pool = new BufferPool(1024, 2);
        ByteBuffer b = pool.take();
        assertThat(b.isDirect()).isTrue();
        assertThat(b.capacity()).isEqualTo(1024);
        assertThat(b.position()).isZero();
        assertThat(b.limit()).isEqualTo(1024);
        assertThat(pool.lent()).isEqualTo(1);
        assertThat(pool.total()).isEqualTo(1);
    }

    @Test
    void neverCreatesMoreThanMaxAndThenReturnsNull() {
        BufferPool pool = new BufferPool(16, 3);
        List<ByteBuffer> taken = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            taken.add(pool.take());
        }
        assertThat(taken).doesNotContainNull();
        var identities = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        identities.addAll(taken);
        assertThat(identities).hasSize(3);       // three different buffers, by identity
        assertThat(pool.take()).isNull();
        assertThat(pool.total()).isEqualTo(3);
        pool.give(taken.get(1));
        assertThat(pool.take()).isSameAs(taken.get(1));       // a place is free again
        assertThat(pool.take()).isNull();
    }

    @Test
    void theBufferGivenBackLastIsLentFirst() {
        BufferPool pool = new BufferPool(16, 3);
        ByteBuffer a = pool.take(), b = pool.take(), c = pool.take();
        pool.give(a);
        pool.give(b);
        pool.give(c);
        assertThat(pool.take()).isSameAs(c);
        assertThat(pool.take()).isSameAs(b);
        assertThat(pool.take()).isSameAs(a);
    }

    @Test
    void aBufferIsReusedInsteadOfAllocated() {
        BufferPool pool = new BufferPool(16, 4);
        ByteBuffer first = pool.take();
        pool.give(first);
        for (int i = 0; i < 1_000; i++) {
            ByteBuffer b = pool.take();
            assertThat(b).isSameAs(first);
            pool.give(b);
        }
        assertThat(pool.total()).isEqualTo(1);
        assertThat(pool.lent()).isZero();
    }

    @Test
    void giveClearsPositionAndLimitButNotTheContent() {
        BufferPool pool = new BufferPool(32, 1);
        ByteBuffer b = pool.take();
        b.put("password=secret".getBytes(StandardCharsets.UTF_8)).flip();
        pool.give(b);
        ByteBuffer next = pool.take();
        assertThat(next).isSameAs(b);
        assertThat(next.position()).isZero();
        assertThat(next.limit()).isEqualTo(32);
        byte[] old = new byte[15];
        next.get(0, old);
        assertThat(new String(old, StandardCharsets.UTF_8)).isEqualTo("password=secret");
    }

    @Test
    void givingBackTwiceIsAnError() {
        BufferPool pool = new BufferPool(16, 2);
        ByteBuffer b = pool.take();
        pool.give(b);
        assertThatThrownBy(() -> pool.give(b)).isInstanceOf(IllegalStateException.class)
                .hasMessage("not lent, or given back twice");
        assertThat(pool.total()).isEqualTo(1);       // the buffer is not twice in the stack
        assertThat(pool.take()).isSameAs(b);
        assertThat(pool.take()).isNotSameAs(b);
    }

    @Test
    void aBufferThatIsNotFromThePoolIsRefused() {
        BufferPool pool = new BufferPool(16, 2);
        assertThatThrownBy(() -> pool.give(ByteBuffer.allocateDirect(16)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(pool.total()).isZero();
    }

    @Test
    void aViewOfALentBufferIsNotTheBuffer() {
        BufferPool pool = new BufferPool(16, 2);
        ByteBuffer b = pool.take();
        // equal content is not enough: the pool knows its buffers by identity
        assertThatThrownBy(() -> pool.give(b.duplicate()))
                .isInstanceOf(IllegalStateException.class);
        assertThat(pool.lent()).isEqualTo(1);
    }

    @Test
    void manyThreadsNeverGetMoreThanMaxBuffersAtOnce() throws Exception {
        BufferPool pool = new BufferPool(64, 4);
        try (var threads = Executors.newFixedThreadPool(16)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (int t = 0; t < 16; t++) {
                results.add(threads.submit(() -> {
                    int got = 0;
                    for (int i = 0; i < 2_000; i++) {
                        ByteBuffer b = pool.take();
                        if (b != null) {
                            b.put(0, (byte) i);
                            got++;
                            pool.give(b);
                        }
                    }
                    return got;
                }));
            }
            int total = 0;
            for (Future<Integer> f : results) {
                total += f.get();
            }
            assertThat(total).isPositive();     // a thread may meet a full pool every time
        }
        assertThat(pool.lent()).isZero();
        assertThat(pool.total()).isBetween(1, 4);
    }
}
