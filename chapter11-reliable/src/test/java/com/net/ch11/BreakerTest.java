package com.net.ch11;

import static com.net.ch11.Breaker.State.CLOSED;
import static com.net.ch11.Breaker.State.HALF_OPEN;
import static com.net.ch11.Breaker.State.OPEN;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

class BreakerTest {

    private final AtomicLong now = new AtomicLong();
    private final Breaker breaker = new Breaker(3, 2_000, now::get);

    @Test
    void opensAfterThreeFailuresInARow() {
        fail(2);
        breaker.success();                                   // the count starts again
        fail(2);
        assertThat(breaker.state()).isEqualTo(CLOSED);

        fail(1);

        assertThat(breaker.state()).isEqualTo(OPEN);
        assertThat(breaker.allows()).isFalse();
    }

    @Test
    void afterThePauseOneRequestIsATest() {
        fail(3);
        now.set(1_999);
        assertThat(breaker.allows()).isFalse();
        now.set(2_000);

        assertThat(breaker.allows()).isTrue();
        assertThat(breaker.state()).isEqualTo(HALF_OPEN);
        assertThat(breaker.allows()).isFalse();              // only one

        breaker.success();
        assertThat(breaker.state()).isEqualTo(CLOSED);
        assertThat(breaker.allows()).isTrue();
    }

    @Test
    void aFailedTestOpensForAWholePauseAgain() {
        fail(3);
        now.set(2_000);
        breaker.allows();

        fail(1);

        assertThat(breaker.state()).isEqualTo(OPEN);
        now.set(3_999);
        assertThat(breaker.allows()).isFalse();
        now.set(4_000);
        assertThat(breaker.allows()).isTrue();
    }

    @Test
    void aLateFailureDoesNotStartThePauseAgain() {
        fail(3);
        now.set(1_500);
        fail(1);                                             // an old request
        now.set(2_000);

        assertThat(breaker.allows()).isTrue();
    }

    /** The rule of the book: without a report, the breaker never leaves HALF_OPEN. */
    @Test
    void aTestThatNeverReportsBlocksForEver() {
        fail(3);
        now.set(2_000);
        breaker.allows();

        now.set(1_000_000);

        assertThat(breaker.allows()).isFalse();
    }

    private void fail(int times) {
        for (int i = 0; i < times; i++) {
            breaker.failure();
        }
    }
}
