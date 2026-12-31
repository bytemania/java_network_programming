package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The speeds depend on the computer, so only the form of the lines is checked. */
@Timeout(180)
class ChannelSpeedTest {

    @Test
    void printsTheLastThreeRounds() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            ChannelSpeed.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).hasSize(3)
                .allMatch(line -> line.matches(
                        "plain +[1-9]\\d*, classic +[1-9]\\d*, "
                                + "post-quantum +[1-9]\\d* MB/s"));
    }
}
