package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

import org.junit.jupiter.api.Test;

class FrameAttacksTest {

    @Test
    void everyChangeIsNoticedExceptACutOffEnd() throws GeneralSecurityException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            FrameAttacks.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).map(String::strip)
                .containsExactly(
                        "untouched        [one tea] [two teas] [end]",
                        "one bit changed  AEADBadTagException",
                        "length changed   AEADBadTagException",
                        "sent twice       [one tea] AEADBadTagException",
                        "exchanged        AEADBadTagException",
                        "one removed      [one tea] AEADBadTagException",
                        "end cut off      [one tea] [two teas]");    // nothing is wrong
    }
}
