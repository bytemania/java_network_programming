package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class TextBytesTest {

    @Test
    void theLengthDependsOnWhatYouCount() {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            TextBytes.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "tea: length() 3, code points 3",
                "  UTF-8       3 bytes  74 65 61",
                "  UTF-16BE    6 bytes  00 74 00 65 00 61",
                "  ISO-8859-1  3 bytes  74 65 61",
                "the (e with accent): length() 3, code points 3",
                "  UTF-8       4 bytes  74 68 c3 a9",
                "  UTF-16BE    6 bytes  00 74 00 68 00 e9",
                "  ISO-8859-1  3 bytes  74 68 e9",
                "tea in Chinese: length() 1, code points 1",
                "  UTF-8       3 bytes  e8 8c b6",
                "  UTF-16BE    2 bytes  83 36",
                "  ISO-8859-1  1 bytes  3f",              // a question mark: lost
                "tea cup: length() 2, code points 1",
                "  UTF-8       4 bytes  f0 9f 8d b5",
                "  UTF-16BE    4 bytes  d8 3c df 75",
                "  ISO-8859-1  1 bytes  3f");
    }
}
