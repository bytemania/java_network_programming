package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class SlowAttackTest {

    @Test
    void onlyWithTheAlarmIsTheHonestCustomerServed() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            SlowAttack.main();
        } finally {
            System.setOut(original);
        }

        var lines = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0)).isEqualTo(
                "only a read timeout: the customer is served never, in 4 seconds");
        // the time varies: the alarm comes one second after each attacker connected
        assertThat(lines.get(1))
                .matches("an alarm after 1 second: the customer is served after \\d+ ms");
    }
}
