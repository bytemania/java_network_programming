package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

/** The clock is a parameter, so no test has to wait. */
class TokenBucketTest {

    private static final long SECOND = 1_000_000_000L;

    @Test
    void itStartsFullAndRefusesWhenEmpty() {
        TokenBucket bucket = new TokenBucket(10, 5, 0);
        for (int i = 0; i < 5; i++) {
            assertThat(bucket.tryTake(1, 0)).isTrue();
        }
        assertThat(bucket.tryTake(1, 0)).isFalse();
    }

    @Test
    void tokensArriveAtTheRate() {
        TokenBucket bucket = new TokenBucket(10, 5, 0);
        bucket.tryTake(5, 0);
        assertThat(bucket.tryTake(1, SECOND / 20)).isFalse();    // only half a token
        assertThat(bucket.tryTake(1, SECOND / 10)).isTrue();     // one after 100 ms
        assertThat(bucket.tryTake(1, SECOND / 10)).isFalse();
    }

    @Test
    void aLongRestNeverFillsItAboveItsSize() {
        TokenBucket bucket = new TokenBucket(10, 5, 0);
        bucket.tryTake(5, 0);
        bucket.tryTake(0, 60 * SECOND);
        assertThat(bucket.level()).isEqualTo(5);
    }

    @Test
    void tryTakeTakesNothingIfThereIsNotEnough() {
        TokenBucket bucket = new TokenBucket(10, 5, 0);
        assertThat(bucket.tryTake(6, 0)).isFalse();
        assertThat(bucket.level()).isEqualTo(5);
    }

    @Test
    void takeAlwaysSucceedsAndSaysHowLongToWait() {
        TokenBucket bucket = new TokenBucket(10, 5, 0);
        assertThat(bucket.take(5, 0)).isZero();
        assertThat(bucket.take(20, 0)).isEqualTo(2 * SECOND);    // a debt of 20 tokens
        assertThat(bucket.level()).isEqualTo(-20);
        assertThat(bucket.tryTake(1, SECOND)).isFalse();         // still in debt
        assertThat(bucket.level()).isCloseTo(-10, within(1e-9));
        assertThat(bucket.tryTake(1, 3 * SECOND)).isTrue();
    }
}
