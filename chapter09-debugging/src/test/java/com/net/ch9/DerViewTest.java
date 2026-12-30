package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class DerViewTest {

    @Test
    void printsTheBytesAndThenTheStructure() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            DerView.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8)).containsSubsequence(
                "0000  30 25 02 01 11 0c 03 74 65 61", "0020  5a 04 04 01 02 03 04",
                "Sequence", "Integer(17)", "UTF8String(tea)", "Integer(250)",
                "GeneralizedTime(19700101000000GMT+00:00)", "DER Octet String[4]",
                "01020304");
    }
}
