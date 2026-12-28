package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Tests the book's program FairServerTest, which is a measurement. */
@Timeout(60)
class FairServerMeasurementTest {

    private static final Pattern LINE = Pattern.compile(
            "(ONE_FOR_ALL|PER_CONNECTION|PER_CLIENT) +(\\d+)/s +(\\d+)/s +(\\d+) ms");

    @Test
    void thePoliteClientsGetMoreWithEveryBetterKindOfLine() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            FairServerTest.main();
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(4);
        long oneLine = politeRate(lines.get(1));
        long perConnection = politeRate(lines.get(2));
        long perClient = politeRate(lines.get(3));
        assertThat(perConnection).isGreaterThan(oneLine * 2);
        assertThat(perClient).isGreaterThan(perConnection * 2);
    }

    private static long politeRate(String line) {
        Matcher m = LINE.matcher(line);
        assertThat(m.matches()).as(line).isTrue();
        return Long.parseLong(m.group(3));
    }
}
