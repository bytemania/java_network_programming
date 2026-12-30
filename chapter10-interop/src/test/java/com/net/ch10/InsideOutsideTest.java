package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class InsideOutsideTest {

    @Test
    void aStringHoldsUtf16AndTheWireCarriesUtf8() {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            InsideOutside.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "length()              2",
                "code points           1",
                "charAt(0), charAt(1)  d83c df75",
                "default charset       UTF-8",
                "getBytes()            f0 9f 8d b5",
                "getBytes(UTF_16BE)    d8 3c df 75",
                "half a cup            3f");             // a question mark, no warning
    }
}
