package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class SerialRiskTest {

    @Test
    void theCastComesTooLateAndTheFilterInTime() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            SerialRisk.main();
        } finally {
            System.setOut(original);
        }

        // with the filter, the code of Surprise does not run a second time
        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "without a filter",
                "  code of Surprise is running",
                "  too late: ClassCastException",
                "with a filter",
                "  java.io.InvalidClassException: filter status: REJECTED",
                "  received Assam");
    }
}
