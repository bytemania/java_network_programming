package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class ConnectionLogTest {

    private static final String PEER = " peer=127\\.0\\.0\\.1:\\d+ ms=\\d+ ";

    @Test
    @Timeout(20)
    void eachConnectionGetsOneLineThatSaysWhyItEnded() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            ConnectionLog.main();
        } finally {
            System.setOut(original);
        }

        // Each line is written when its connection ends, so the order may vary
        assertThat(bytes.toString(StandardCharsets.UTF_8).lines().sorted()).satisfiesExactly(
                line -> assertThat(line).matches(
                        "conn=1" + PEER + "in=300 out=300 end=\"closed by client\""),
                line -> assertThat(line).matches(
                        "conn=2" + PEER + "in=5 out=5 end=\"Read timed out\""),
                line -> assertThat(line).matches(
                        "conn=3" + PEER + "in=20 out=20 end=\"Connection reset\""));
    }
}
