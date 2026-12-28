package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;

class BucketDemoTest {

    /** The clock is simulated, so every run prints what the book shows. */
    @Test
    void printsTheNumbersOfTheBook() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            BucketDemo.main();
        } finally {
            System.setOut(console);
        }
        assertThat(bytes.toString().replace(',', '.').lines()).containsExactly(
                " time  requests  accepted  tokens left",
                "0.0 s         8         5            0",
                "0.1 s         2         1            0",
                "0.2 s         2         1            0",
                "0.3 s         1         1            0",
                "0.4 s         1         1            0",
                "0.5 s         0         0            1",
                "0.6 s         0         0            2",
                "0.7 s         0         0            3",
                "0.8 s         0         0            4",
                "0.9 s         8         5            0",
                "1.0 s         1         1            0",
                "1.1 s         0         0            1");
    }
}
