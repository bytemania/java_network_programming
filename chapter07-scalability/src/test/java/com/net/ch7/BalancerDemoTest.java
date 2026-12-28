package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class BalancerDemoTest {

    private static final Pattern LINE = Pattern.compile("  (all three run|server 2 is gone)"
            + " +(\\d+) ms, connections +(\\d+) +(\\d+) +(\\d+), failed (\\d+)");

    @Test
    void theSlowServerGetsFewerAndNoClientFails() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            BalancerDemo.main();
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(6);
        assertThat(lines.get(0)).isEqualTo("taking turns");
        assertThat(lines.get(3)).isEqualTo("least connections");

        int[] turns = connections(lines.get(1));
        assertThat(turns).containsExactly(100, 100, 100);
        int[] least = connections(lines.get(4));
        assertThat(least[2]).isLessThan(least[0]).isLessThan(least[1]);     // the slow one
        for (int line : new int[] {2, 5}) {
            int[] gone = connections(lines.get(line));
            assertThat(gone[1]).isZero();
            assertThat(gone[0] + gone[2]).isEqualTo(300);
        }
    }

    /** The connections of the three servers; also checks that no client failed. */
    private static int[] connections(String line) {
        Matcher m = LINE.matcher(line);
        assertThat(m.matches()).as(line).isTrue();
        assertThat(m.group(6)).isEqualTo("0");
        return new int[] {Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)),
                Integer.parseInt(m.group(5))};
    }
}
