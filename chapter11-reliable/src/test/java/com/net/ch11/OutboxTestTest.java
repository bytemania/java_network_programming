package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The sender is a process of its own; only what the program itself prints is checked. */
@Timeout(60)
class OutboxTestTest {

    @Test
    void afterTheCrashNothingIsTakenTwiceAndTheRefusedOneIsPutAside() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            OutboxTest.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "sender starts (crash)",
                "  still waiting: 3, cents taken: 320",
                "sender starts (normal)",
                "  still waiting: 0, cents taken: 770",
                "left in the folder: 1000.failed",
                "left in the folder: 1002.failed");
    }
}
