package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The times depend on the computer; the bytes are those of the book. */
@Timeout(300)
class HandshakeCostTest {

    @Test
    void countsTheBytesOfTheThreeHandshakes() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            HandshakeCost.main();
        } finally {
            System.setOut(original);
        }

        var lines = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        assertThat(lines).hasSize(3);
        assertThat(lines.get(0)).matches("x25519 with Ed25519 +312 bytes +\\d+\\.\\d\\d ms");
        assertThat(lines.get(1)).matches("hybrid with Ed25519 +2584 bytes +\\d+\\.\\d\\d ms");
        assertThat(lines.get(2))
                .matches("hybrid with ML-DSA-65 +9074 bytes +\\d+\\.\\d\\d ms");
    }
}
