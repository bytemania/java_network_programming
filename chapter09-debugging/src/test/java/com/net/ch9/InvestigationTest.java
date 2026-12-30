package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

@EnabledOnOs(OS.MAC)
class InvestigationTest {

    @Test
    @Timeout(30)
    void findsTheWorkersInReadAndShowsThatATimeoutCuresIt() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            Investigation.main();
        } finally {
            System.setOut(original);
        }
        String output = bytes.toString(StandardCharsets.UTF_8);

        String[] runs = output.split("=== server with read timeout \\d+\\R");
        assertThat(runs).as(output).hasSize(3);          // the first part is empty
        assertThat(runs[1]).contains("healthy:   answer 7", "later:     Read timed out",
                "open:      4");
        assertThat(runs[2]).contains("healthy:   answer 7", "later:     answer 7",
                "open:      0");
        // Line 26 of SickServer is the read, line 24 the accept
        for (int i = 1; i <= 4; i++) {
            assertThat(runs[1]).contains("worker-" + i + ":  line 26");
            assertThat(runs[2]).contains("worker-" + i + ":  line 24");
        }
    }
}
