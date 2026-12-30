package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The times depend on the disk, so only their order is checked. */
@Timeout(60)
class ForceCostTest {

    @Test
    void waitingAfterEachRecordCostsFarMoreThanNeverWaiting() throws IOException {
        ForceCost.measure(0);                                // warm up

        long never = ForceCost.measure(0);
        long each = ForceCost.measure(1);

        assertThat(never).isPositive();
        assertThat(each).isGreaterThan(5 * never);
    }
}
