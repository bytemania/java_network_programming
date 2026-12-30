package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class ThreeWaysTest {

    @Test
    void onlyRetriesWithAMemoryTakeEachPaymentOnce() throws IOException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            ThreeWays.main();
        } finally {
            System.setOut(original);
        }

        // the seed is fixed, and the payments come one after the other
        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "one try               customers with a receipt 409, cents taken 456",
                "up to 10 tries        customers with a receipt 500, cents taken 557",
                "10 tries and memory   customers with a receipt 500, cents taken 500");
    }

    @Test
    void theLinkLosesAboutATenthInEachDirection() {
        Random random = new Random(1);
        var losses = java.util.stream.Stream.generate(() -> ThreeWays.loss(random))
                .limit(10_000).toList();

        assertThat(losses).filteredOn(LossyLink.Loss.REQUEST::equals)
                .hasSizeBetween(900, 1_100);
        assertThat(losses).filteredOn(LossyLink.Loss.ANSWER::equals)
                .hasSizeBetween(900, 1_100);
    }
}
