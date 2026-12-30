package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class CrossTestTest {

    @BeforeAll
    static void needsPython() {
        boolean found;
        try {
            found = new ProcessBuilder("python3", "--version")
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start().waitFor() == 0;
        } catch (IOException | InterruptedException e) {
            found = false;
        }
        assumeTrue(found, "python3 is not installed");
    }

    @Test
    void theOrdersBeginAtTheLimitsAndAreAlwaysTheSame() {
        List<Order> orders = CrossTest.orders();

        assertThat(orders).hasSize(10_000).isEqualTo(CrossTest.orders());
        assertThat(orders.get(0)).isEqualTo(new Order(0, 0, 0, ""));
        assertThat(orders).extracting(Order::id).contains(0x8000_0000L, Order.U32);
    }

    @Test
    void aCorrectPeerAgreesInBytesAndValues() throws Exception {
        assertThat(run()).containsExactly(
                "10000 orders, exit code 0",
                "different bytes:  0",
                "different values: 0  ");
    }

    @Test
    void theWrongSignShowsInTheValuesButNotInTheBytes() throws Exception {
        assertThat(run("signed")).containsExactly(
                "10000 orders, exit code 0",
                "different bytes:  0",
                "different values: 4944  sent id 2822450791, the peer read -1472516505");
    }

    private static List<String> run(String... args) throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            CrossTest.main(args);
        } finally {
            System.setOut(original);
        }
        return bytes.toString(StandardCharsets.UTF_8).lines().toList();
    }
}
