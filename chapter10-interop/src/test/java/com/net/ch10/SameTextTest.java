package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.junit.jupiter.api.Test;

class SameTextTest {

    @Test
    void equalTextsNeedNormalisingAndTheWireNeedsAFixedLocale() {
        PrintStream original = System.out;
        Locale country = Locale.getDefault();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            SameText.main();
        } finally {
            System.setOut(original);
            Locale.setDefault(country);          // the program changes it
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "63 61 66 c3 a9",
                "63 61 66 65 cc 81",
                "equals:            false",
                "equals after NFC:  true",
                "en_US  price 3.20  command quit",
                "de_DE  price 3,20  command quit",
                "tr_TR  price 3,20  command qu<0131>t",    // an i without a dot
                "fixed: price 3.20  command quit");
    }
}
