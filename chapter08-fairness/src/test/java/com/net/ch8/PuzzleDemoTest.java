package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(120)
class PuzzleDemoTest {

    @Test
    void anAnswerIsOnlyGoodForItsConnectionAndMinute() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            PuzzleDemo.main();
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(8);
        for (int i = 0; i < 4; i++) {
            assertThat(lines.get(i + 1)).matches(" *" + (8 + 4 * i) + " .* ms .* ms");
        }
        // The other connection or minute could match by chance once in a million (20 bits).
        assertThat(lines.subList(5, 8)).containsExactly(
                "my connection       true",
                "another connection  false",
                "a minute later      false");
    }
}
