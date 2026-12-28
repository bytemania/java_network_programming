package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RetryStormTest {

    private static List<String> printed(Runnable program) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            program.run();
        } finally {
            System.setOut(console);
        }
        return bytes.toString().lines().toList();
    }

    /** The random seed is fixed, so every run gives the numbers printed in the book. */
    @Test
    void jitterServesEverybodySoonerWithFewerAttempts() {
        List<String> lines = printed(RetryStorm::main);
        assertThat(lines).hasSize(4);
        assertThat(lines.get(0).replace(',', '.'))
                .startsWith("wait 100. 200. 400 ... ms: all served after 25.5 s. 5500");
        assertThat(lines.get(1).strip().split(" +")).containsExactly("1000", "900", "0",
                "800", "0", "0", "0", "700", "0", "0", "0", "0", "0", "0", "0", "600");
        assertThat(lines.get(2).replace(',', '.'))
                .isEqualTo("wait a random part of it: all served after 3.4 s. 3574 attempts");
        assertThat(lines.get(3).strip().split(" +")).containsExactly("1000", "900", "408",
                "485", "160", "158", "161", "102", "38", "35", "39", "21", "22", "9",
                "14", "1");
    }

    @Test
    void theServerServesOnlyItsCapacityInEachStep() {
        // Everybody comes back in the next step: 100 are served each time, in 10 steps.
        List<String> lines = printed(() -> RetryStorm.simulate("next step", n -> 1));
        assertThat(lines.get(0).replace(',', '.'))
                .isEqualTo("next step: all served after 0.9 s. 5500 attempts");
    }

    @Test
    void putAddsStepsAsFarAsNeeded() {
        List<List<Integer>> steps = new ArrayList<>();
        RetryStorm.put(steps, 2, 5, 3);
        assertThat(steps).containsExactly(List.of(), List.of(), List.of(5, 5, 5));
    }
}
