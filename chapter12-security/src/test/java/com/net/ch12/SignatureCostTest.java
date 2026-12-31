package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The times depend on the computer, so only the lines and their names are checked. */
@Timeout(180)
class SignatureCostTest {

    @Test
    void measuresBothAlgorithmsWithBothLibraries() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            SignatureCost.main();
        } finally {
            System.setOut(original);
        }

        var lines = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        String times = " +sign \\d+\\.\\d\\d ms, check \\d+\\.\\d\\d ms";
        assertThat(lines).hasSize(4);
        assertThat(lines.get(0)).matches("Ed25519 +with JDK" + times);
        assertThat(lines.get(1)).matches("Ed25519 +with BC" + times);
        assertThat(lines.get(2)).matches("ML-DSA-65 with JDK" + times);
        assertThat(lines.get(3)).matches("ML-DSA-65 with BC" + times);
    }
}
