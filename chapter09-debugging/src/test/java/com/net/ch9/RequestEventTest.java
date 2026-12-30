package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class RequestEventTest {

    @Test
    @Timeout(30)
    void bothRequestsAreInTheRecordingWithTheirDuration() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            RequestEvent.main();
        } finally {
            System.setOut(original);
        }
        String output = bytes.toString(StandardCharsets.UTF_8);

        assertThat(millis(output, "price of tea +ok")).isBetween(5L, 99L);
        assertThat(millis(output, "price of gold +slow supplier")).isGreaterThanOrEqualTo(120L);
    }

    private static long millis(String output, String rest) {
        var line = Pattern.compile("(?m)^ *(\\d+) ms  " + rest + "$").matcher(output);
        assertThat(line.find()).as(output).isTrue();
        return Long.parseLong(line.group(1));
    }
}
