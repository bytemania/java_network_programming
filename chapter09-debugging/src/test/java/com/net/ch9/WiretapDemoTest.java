package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class WiretapDemoTest {

    @Test
    @Timeout(20)
    void theMistakeShowsAsAnEmptyTextAndThenATimeout() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            WiretapDemo.main();
        } finally {
            System.setOut(original);
        }

        // The server answered both questions with four bytes, so the mistake is the client's
        assertThat(bytes.toString(StandardCharsets.UTF_8)).containsSubsequence(
                "#1 --> 14 bytes", "#1 <-- 4 bytes", "00 00 00 fa",
                "client: price of tea = \"\"",
                "#1 --> 17 bytes", "#1 <-- 4 bytes", "00 00 01 40",
                "client: price of coffee = java.net.SocketTimeoutException: Read timed out");
    }
}
