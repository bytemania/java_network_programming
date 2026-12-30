package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(20)
class UnknownResultTest {

    @Test
    void theSameExceptionForTwoDifferentAccidents() throws IOException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            UnknownResult.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "lost: NONE     client: receipt 1               desk took 320 cents",
                "lost: REQUEST  client: java.io.EOFException    desk took 0 cents",
                "lost: ANSWER   client: java.io.EOFException    desk took 320 cents");
    }

    @Test
    void aSlowDeskIsATimeoutAlthoughItStillTakesTheMoney() throws Exception {
        try (CashDesk desk = new CashDesk(300)) {
            assertThatThrownBy(() -> UnknownResult.pay(desk.port(), 1, 320, 50))
                    .isInstanceOf(SocketTimeoutException.class);

            long deadline = System.nanoTime() + 5_000_000_000L;
            while (desk.charged() == 0 && System.nanoTime() < deadline) {
                Thread.sleep(20);
            }
            assertThat(desk.charged()).isEqualTo(320);
        }
    }
}
