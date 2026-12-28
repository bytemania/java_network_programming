package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class OneGreedyTest {

    private static final Pattern LINE = Pattern.compile("  one line for (all|each) +"
            + "polite clients: (\\d+) refused, the last waited (\\d+) ms");

    @Test
    void aLineForEachClientProtectsThePoliteOnes() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            OneGreedy.main();
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(6);
        assertThat(lines.get(0)).isEqualTo("a line has 1000 places");
        assertThat(lines.get(3)).isEqualTo("a line has 100 places");

        // 1000 places: nobody is refused, but one line means waiting behind 500 requests.
        assertThat(number(lines.get(1), 2)).isZero();
        assertThat(number(lines.get(1), 3)).isGreaterThanOrEqualTo(500);
        assertThat(number(lines.get(2), 2)).isZero();
        assertThat(number(lines.get(2), 3)).isLessThan(number(lines.get(1), 3) / 5);

        // 100 places: one line is full of greedy requests. The worker may free one place
        // while the polite clients arrive.
        assertThat(number(lines.get(4), 2)).isGreaterThanOrEqualTo(8);
        assertThat(number(lines.get(5), 2)).isZero();
    }

    private static long number(String line, int group) {
        Matcher m = LINE.matcher(line);
        assertThat(m.matches()).as(line).isTrue();
        return Long.parseLong(m.group(group));
    }
}
