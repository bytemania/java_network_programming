package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class WrongCharsetTest {

    @Test
    void theWrongTableMakesTextStrangeOrLosesIt() {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            WrongCharset.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "the text:                    th<00E9> <8336>",
                "UTF-8 read as UTF-8:         th<00E9> <8336>",
                "UTF-8 read as windows-1252:  th<00C3><00A9> <00E8><0152><00B6>",
                "... and sent on as UTF-8:    8 bytes became 13",
                "written as Latin-1:          th<00E9> ?",
                "Latin-1 read as UTF-8:       th<FFFD> ?",
                "strict decoder:  java.nio.charset.MalformedInputException: "
                        + "Input length = 1");
    }

    @Test
    void asciiShowsOneCodePointForASignOfTwoChars() {
        assertThat(WrongCharset.ascii("")).isEmpty();
        assertThat(WrongCharset.ascii("a~ \ud83c\udf75")).isEqualTo("a~ <1F375>");
        assertThat(WrongCharset.ascii("\u007f")).isEqualTo("<007F>");
    }
}
