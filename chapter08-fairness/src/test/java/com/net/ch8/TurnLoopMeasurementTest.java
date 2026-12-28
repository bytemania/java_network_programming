package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Tests the book's program TurnLoopTest, which is a measurement. */
@Timeout(60)
class TurnLoopMeasurementTest {

    private static final String TIMES =
            " +median \\d+[.,]\\d\\d ms, slowest \\d+[.,]\\d\\d ms";

    @Test
    void printsOneLineForEachWayOfReading() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            TurnLoopTest.main();
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0)).matches("read once per turn" + TIMES);
        // "Read until empty" depends on luck: it may not answer at all.
        assertThat(lines.get(1)).matches(
                "read until empty(" + TIMES + "| +no answer within 3 seconds)");
    }
}
