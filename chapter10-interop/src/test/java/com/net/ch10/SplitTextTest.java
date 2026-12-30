package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class SplitTextTest {

    @Test
    void onlyOneDecoderForTheWholeStreamKeepsTheCharacters() throws IOException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            SplitText.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "each part on its own: th<FFFD><FFFD> <FFFD><FFFD><FFFD>",
                "one decoder for all:  th<00E9> <8336>");
    }

    @Test
    void aReadGivesAtMostThreeBytes() throws IOException {
        var in = new SplitText.SmallReads(new ByteArrayInputStream(new byte[10]));

        assertThat(in.read(new byte[10])).isEqualTo(3);
        assertThat(in.read(new byte[2])).isEqualTo(2);       // never more than asked for
    }
}
