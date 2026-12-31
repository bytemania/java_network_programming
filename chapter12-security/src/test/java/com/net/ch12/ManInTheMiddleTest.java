package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

import org.junit.jupiter.api.Test;

class ManInTheMiddleTest {

    @Test
    void theMessageIsReadAndChangedAndOnlyTheKeysBetrayIt()
            throws GeneralSecurityException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            ManInTheMiddle.main();
        } finally {
            System.setOut(original);
        }

        var lines = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        assertThat(lines).hasSize(4).startsWith(
                "mallory reads: send it to Mill Road 1",
                "shop receives: send it to Dark Lane 9");
        assertThat(lines.get(2)).startsWith("key at anna:   ");
        assertThat(lines.get(3)).startsWith("key at shop:   ");
        assertThat(lines.get(2).substring(15)).hasSize(16)
                .isNotEqualTo(lines.get(3).substring(15));
    }
}
