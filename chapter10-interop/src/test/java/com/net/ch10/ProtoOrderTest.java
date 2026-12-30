package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.InvalidProtocolBufferException;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class ProtoOrderTest {

    @Test
    void theLibraryAcceptsStrangeMessages() throws InvalidProtocolBufferException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            ProtoOrder.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).map(String::strip)
                .containsExactly(
                        "same bytes as by hand: true",
                        "3000000000 cents: -1294967296, or 3000000000",
                        "cents twice         id 1001, cents 5, written again: 08 e9 07 10 05",
                        "field 5 is unknown  id 1001, cents 320, written again: "
                                + "08 e9 07 10 c0 02 2a 02 68 69",
                        "no cents            id 1001, cents 0, written again: 08 e9 07",
                        "no bytes at all     id 0, cents 0, written again:",
                        "cut off             refused");
    }
}
