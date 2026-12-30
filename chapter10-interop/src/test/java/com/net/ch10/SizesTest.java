package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class SizesTest {

    @Test
    void protobufIsTheSmallestAndJsonTheLargestUntilCompressed() throws IOException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            Sizes.main();
        } finally {
            System.setOut(original);
        }

        // the plain sizes of the book; the compressed ones depend on the zlib of the JDK
        assertThat(bytes.toString(StandardCharsets.UTF_8).lines())
                .map(line -> line.strip().replaceAll(" +\\d+$", "").replaceAll(" +", " "))
                .containsExactly(
                        "1 order(s), plain and deflated",
                        "binary 23", "Protobuf 20", "DER 24", "JSON 55", "Java objects 132",
                        "1000 order(s), plain and deflated",
                        "binary 20500", "Protobuf 17500", "DER 21500", "JSON 52500",
                        "Java objects 31112");
    }
}
