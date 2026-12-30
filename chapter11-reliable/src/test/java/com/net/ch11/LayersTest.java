package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class LayersTest {

    @Test
    void triesInSeveralLayersMultiply() {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            Layers.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "1 layers:  3 requests, or 3 if only one layer tries again",
                "2 layers:  9 requests, or 3 if only one layer tries again",
                "3 layers: 27 requests, or 3 if only one layer tries again",
                "4 layers: 81 requests, or 3 if only one layer tries again");
    }
}
