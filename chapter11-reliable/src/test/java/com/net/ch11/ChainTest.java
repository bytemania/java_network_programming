package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The times vary, so they are cut off the lines. */
@Timeout(30)
class ChainTest {

    @Test
    void withADeadlineNobodyWorksForACustomerWhoHasGone() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            Chain.main();
        } finally {
            System.setOut(original);
        }

        var lines = bytes.toString(StandardCharsets.UTF_8).lines()
                .map(line -> line.replaceFirst("^ +\\d+ ms +", "")
                        .replaceFirst(" \\d+ ms left", " N ms left")
                        .replaceAll(" +", " "))
                .toList();
        // the kitchen and the store go on after the customer has left
        assertThat(lines).startsWith(
                "no deadline in the request", "shop has worked 300 ms",
                "customer gives up", "kitchen has worked 300 ms",
                "store has worked 300 ms", "with a deadline");
        // refusal and the customer's answer come almost together
        assertThat(lines.subList(6, lines.size())).containsExactlyInAnyOrder(
                "shop has worked 300 ms", "kitchen refuses, only N ms left",
                "customer gives up");
    }
}
