package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class HashRingDemoTest {

    @Test
    void theRingMovesFarFewerClientsThanTheRemainder() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            HashRingDemo.main();
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(4);
        assertThat(moved(lines.get(0))).isBetween(78.0, 82.0);
        assertThat(moved(lines.get(3))).isBetween(15.0, 25.0);        // 200 points each

        for (String line : lines.subList(1, 4)) {
            String clients = line.substring(line.indexOf('[') + 1, line.indexOf(']'));
            assertThat(Arrays.stream(clients.split(", ")).mapToInt(Integer::parseInt).sum())
                    .isEqualTo(HashRingDemo.CLIENTS);
        }
    }

    private static double moved(String line) {
        Matcher m = Pattern.compile("(\\d+[.,]\\d) % move").matcher(line);
        assertThat(m.find()).as(line).isTrue();
        return Double.parseDouble(m.group(1).replace(',', '.'));
    }
}
