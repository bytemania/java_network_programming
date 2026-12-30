package com.net.appd;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class RescueTest {

    @Test
    @Timeout(60)
    void theLastDumpOfAKilledProgramIsRescued() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            Rescue.main(new String[0]);
        } finally {
            System.setOut(original);
        }

        // More than one line: a real dump, and not the word "none"
        assertThat(bytes.toString(StandardCharsets.UTF_8).strip())
                .matches("[1-9]\\d* events, last dump: \\d{2,} lines");
    }
}
