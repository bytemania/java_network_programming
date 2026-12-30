package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class SlowReadsTest {

    private static final Pattern REPORT =
            Pattern.compile(" *(\\d+) ms for 1 byte, at main, line \\d+");

    @Test
    @Timeout(30)
    void theFourSlowAnswersAreReported() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            SlowReads.main();
        } finally {
            System.setOut(original);
        }

        List<String> lines = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        assertThat(lines).last().isEqualTo("100 requests are done");
        // A busy machine may add slow reads of its own, so look only for the four made ones
        List<Long> millis = lines.stream().map(REPORT::matcher).filter(m -> m.matches())
                .map(m -> Long.parseLong(m.group(1))).toList();
        for (long made : List.of(50L, 100L, 150L, 200L)) {
            assertThat(millis).anyMatch(ms -> ms >= made && ms < made + 45);
        }
    }
}
