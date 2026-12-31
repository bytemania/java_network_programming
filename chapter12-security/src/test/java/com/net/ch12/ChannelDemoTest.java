package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class ChannelDemoTest {

    /** The sizes are those of the book; the two directions may be printed in any mix. */
    @Test
    void showsTheSizesOfAllFramesAndHowBothSidesEnded() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            ChannelDemo.main();
        } finally {
            System.setOut(original);
        }

        var lines = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        assertThat(sizes(lines, "-->"))
                .containsExactly(1274, 25, 85, 24, 24, 26, 21);
        assertThat(sizes(lines, "<--")).containsExactly(1136, 85, 30, 21);
        assertThat(lines).contains("the shop got: one, two, three, the end",
                "anna got: thank you");
    }

    private static List<Integer> sizes(List<String> lines, String arrow) {
        return lines.stream().filter(l -> l.startsWith(arrow))
                .map(l -> Integer.parseInt(l.substring(7, 11).strip())).toList();
    }
}
