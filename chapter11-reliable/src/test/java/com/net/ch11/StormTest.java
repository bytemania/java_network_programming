package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The threads run in another order each time, so only the rule is checked. */
@Timeout(120)
class StormTest {

    @Test
    void theOnceDeskKeepsTheRuleForEverySeed() throws Exception {
        for (int seed = 1; seed <= 5; seed++) {
            assertThat(Storm.check(seed, new OnceDesk(Storm.BANK))).as("seed %d", seed)
                    .isZero();
        }
    }

    @Test
    void theStormCatchesTheMistakeOfTheRememberingDesk() throws Exception {
        int wrong = 0;
        for (int seed = 1; seed <= 5; seed++) {
            wrong += Storm.check(seed, new RememberingDesk(Storm.BANK));
        }

        assertThat(wrong).isPositive();                      // a test that can see
    }

    @Test
    void theSameSeedLosesTheSameMessages() {
        var first = Storm.lossFrom(7);
        var again = Storm.lossFrom(7);
        var expected = new Random(7);

        for (int i = 0; i < 100; i++) {
            LossyLink.Loss loss = ThreeWays.loss(expected);
            assertThat(first.get()).isEqualTo(loss);
            assertThat(again.get()).isEqualTo(loss);
        }
    }
}
