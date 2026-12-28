package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(90)
class LoopScalingTest {

    @Test
    void oneLoopCannotAnswerMoreThanItsWorkAllows() throws Exception {
        // 200 us of work for each message: one thread manages at most 5000 per second.
        // The margin allows for messages counted a little late.
        assertThat(LoopScaling.measure("1", 200, 2)).isBetween(1L, 5_500L);
    }

    @Test
    void printsOneLineForEachDesign() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            LoopScaling.main(new String[] {"1"});
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(6);
        List<String> designs = List.of("1", "2", "4", "8", "virtual");
        for (int i = 0; i < designs.size(); i++) {
            assertThat(lines.get(i + 1)).matches(designs.get(i) + " +\\d+/s +\\d+/s");
        }
    }
}
