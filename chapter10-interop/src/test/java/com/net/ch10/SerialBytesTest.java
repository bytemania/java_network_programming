package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class SerialBytesTest {

    @Test
    void theBytesBeginWithTheMagicNumberAndNameTheClass() throws IOException {
        byte[] bytes = SerialBytes.write(new SerialBytes.Tea());

        assertThat(bytes).hasSize(97)
                .startsWith((byte) 0xac, (byte) 0xed, (byte) 0x00, (byte) 0x05);
        assertThat(new String(bytes, StandardCharsets.ISO_8859_1))
                .contains("com.net.ch10.SerialBytes$Tea", "cents", "name", "Assam");
    }

    @Test
    void oneChangedByteIsAnotherVersionOfTheClass() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            SerialBytes.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).startsWith("97 bytes")
                .endsWith(
                        "java.io.InvalidClassException:",
                        "  com.net.ch10.SerialBytes$Tea; local class incompatible:",
                        "  stream classdesc serialVersionUID = 2,",
                        "  local class serialVersionUID = 1");
    }
}
