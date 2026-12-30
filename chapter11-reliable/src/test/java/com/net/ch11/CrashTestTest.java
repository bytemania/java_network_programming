package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class CrashTestTest {

    @Test
    void afterEachCrashTheFileHoldsThePaymentExactlyOnce() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            CrashTest.main();
        } finally {
            System.setOut(original);
        }

        String starts = "  desk starts, and remembers {}";
        String lost = "  client: java.io.EOFException";
        String paid = "  client: receipt 1001";
        String file = "  in the file: {1001=320}";
        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "crash: before", starts, lost, starts, paid, file,
                "crash: half", starts, lost, starts, paid, file,
                "crash: after", starts, lost,
                "  desk starts, and remembers {1001=320}", paid, file);
    }
}
