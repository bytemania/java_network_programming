package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class RandomNumbersTest {

    @Test
    void theFixedSeedRepeatsAndTheRealOneDoesNot() {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            RandomNumbers.main();
        } finally {
            System.setOut(original);
        }

        var lines = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        String fixed = "fixed seed: 4ae8e7573b4a20eb3e28f68d30cba971";   // as in the book
        assertThat(lines).hasSize(4).startsWith(fixed, fixed);
        assertThat(lines.get(2)).matches("real seed: [0-9a-f]{32}")
                .isNotEqualTo(lines.get(3));
    }

    @Test
    void theFixedEntropyIsOnlyZeros() {
        var entropy = new RandomNumbers.FixedEntropy(129);

        assertThat(entropy.getEntropy()).containsOnly(0).hasSize(17);  // rounded up
        assertThat(entropy.isPredictionResistant()).isFalse();
    }
}
