package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class NumberTextTest {

    @Test
    void parseIntAcceptsMoreThanTheStrictPattern() {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            NumberText.main();
        } finally {
            System.setOut(original);
        }

        // text, Integer.parseInt, pattern
        assertThat(bytes.toString(StandardCharsets.UTF_8).lines())
                .map(line -> line.strip().replaceAll(" +(?=\\S+$)| {2,}", "|"))
                .containsExactly(
                        "\"5\"|5|accepted",
                        "\"05\"|5|rejected",
                        "\"+5\"|5|rejected",
                        "\" 5\"|error|rejected",
                        "\"<0665>\"|5|rejected",          // an Arabic digit
                        "\"1_000\"|error|rejected",
                        "\"0x10\"|error|rejected",
                        "\"1e3\"|error|rejected",
                        "\"\"|error|rejected",
                        "\"4294967296\"|error|rejected");
    }
}
