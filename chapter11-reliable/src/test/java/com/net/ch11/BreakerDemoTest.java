package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class BreakerDemoTest {

    @Test
    void onlyFiveRequestsGoToTheDeadServer() {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            BreakerDemo.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                " 2200 ms  OPEN",
                " 4200 ms  HALF_OPEN, one test",
                " 4200 ms  OPEN again",
                " 6200 ms  HALF_OPEN, one test",
                " 6200 ms  OPEN again",
                " 8200 ms  HALF_OPEN, one test",
                " 8200 ms  CLOSED",
                "sent 43, to a dead server 5, refused at once 57");
    }
}
