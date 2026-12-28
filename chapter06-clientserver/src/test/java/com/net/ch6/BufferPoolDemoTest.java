package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BufferPoolDemoTest {

    @Test
    void theRoundsOfTheBookGiveThreeTimingsAndTheTwoMistakes() throws Exception {
        List<String> lines = new ArrayList<>();
        BufferPoolDemo.Findings f = BufferPoolDemo.run(2_000, 200, lines::add);
        assertThat(f.timings()).extracting(BufferPoolDemo.Timing::name)
                .containsExactly("allocate (heap)", "allocateDirect", "pool");
        assertThat(lines).hasSize(3 + 2 + 1);
        assertThat(f.stillReadable()).isEqualTo("password=secret");
        assertThat(f.givenTwice()).isEqualTo("not lent, or given back twice");
        assertThat(lines.get(3)).isEqualTo("the next borrower can read: password=secret");
        assertThat(lines.get(4)).isEqualTo("given back twice: not lent, or given back twice");
        assertThat(lines.get(5)).isEqualTo(
                "200 connections, all idle: 0 buffers lent, 1 ever allocated");
    }

    @Test
    void manyIdleConnectionsOfTheServerNeedNoBufferAtAll() throws Exception {
        BufferPoolDemo.Idle idle = BufferPoolDemo.idle(1_000);
        assertThat(idle.connections()).isEqualTo(1_000);
        assertThat(idle.lent()).isZero();                 // 1000 x 16 KiB would be 16 MiB
        assertThat(idle.allocated()).isEqualTo(1);        // one was enough to log them all in
    }

    @Test
    void theIdleLineHasTheFormatOfTheOutputListing() {
        assertThat(new BufferPoolDemo.Idle(1000, 0, 1).toString())
                .isEqualTo("1000 connections, all idle: 0 buffers lent, 1 ever allocated");
    }

    @Test
    void thePoolIsFasterThanAllocatingADirectBufferEachTime() throws Exception {
        BufferPoolDemo.Findings f = BufferPoolDemo.run(5_000, 10, _ -> { });
        long direct = f.timings().get(1).nanos();
        long pool = f.timings().get(2).nanos();
        assertThat(pool).isLessThan(direct);
    }

    @Test
    void theLineHasTheFormatOfTheOutputListing() {
        assertThat(new BufferPoolDemo.Timing("pool", 28, 16, 1).toString())
                .isEqualTo("pool                 28 ns each; direct buffers now:    16,    1 MiB");
    }
}
