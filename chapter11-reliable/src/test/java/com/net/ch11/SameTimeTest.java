package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The number of tries depends on the timing, so only the outcome is checked. */
@Timeout(30)
class SameTimeTest {

    @Test
    void theRememberingDeskTakesTheMoneyMoreThanOnce() throws Exception {
        try (CashDesk desk = new RememberingDesk(SameTime.BANK)) {
            assertThat(output(desk)).contains("receipt");
            assertThat(desk.charged()).isGreaterThan(320);
        }
    }

    @Test
    void theOnceDeskTakesItOnce() throws Exception {
        try (CashDesk desk = new OnceDesk(SameTime.BANK)) {
            assertThat(output(desk)).contains("try 1: Read timed out", "receipt 1");
            assertThat(desk.charged()).isEqualTo(320);
        }
    }

    private static String output(CashDesk desk) throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            SameTime.run(desk);
        } finally {
            System.setOut(original);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
