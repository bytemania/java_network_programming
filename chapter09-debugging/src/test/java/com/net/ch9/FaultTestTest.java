package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class FaultTestTest {

    @Test
    @Timeout(30)
    void eachFaultEndsInItsOwnWay() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            FaultTest.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).satisfiesExactly(
                line -> assertThat(line).startsWith("NONE").endsWith("20 bytes"),
                line -> assertThat(line).startsWith("LATE").endsWith("20 bytes"),
                line -> assertThat(line).startsWith("DRIP").endsWith("20 bytes"),
                line -> assertThat(line).startsWith("SILENT").contains("SocketTimeoutException"),
                line -> assertThat(line).startsWith("CUT").endsWith("java.io.EOFException"),
                line -> assertThat(line).startsWith("RESET").contains("Connection reset"));
    }
}
