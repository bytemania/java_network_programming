package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class ThrottleTest {

    private static final Pattern LINE = Pattern.compile(
            "(no limit|2 MB/s each) +([\\d.,]+) MB/s +([\\d.,]+) MB/s");

    @Test
    void theLimitSlowsTheGreedyClientAndLeavesThePoliteOneAlone() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            Throttle.main();
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(3);
        assertThat(rate(lines.get(1), 2)).isGreaterThan(20);            // as fast as it can
        assertThat(rate(lines.get(2), 2)).isBetween(1.5, 2.5);          // held at the limit
        for (String line : lines.subList(1, 3)) {
            assertThat(rate(line, 3)).isBetween(0.7, 1.2);              // 100 kB, 100 ms
        }
    }

    private static double rate(String line, int group) {
        Matcher m = LINE.matcher(line);
        assertThat(m.matches()).as(line).isTrue();
        return Double.parseDouble(m.group(group).replace(',', '.'));
    }
}
