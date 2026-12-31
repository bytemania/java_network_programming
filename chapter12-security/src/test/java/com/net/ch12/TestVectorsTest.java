package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

import org.junit.jupiter.api.Test;

class TestVectorsTest {

    @Test
    void allThreeExamplesAgree() throws GeneralSecurityException {
        assertThat(printed(() -> TestVectors.main())).containsExactly(
                "X25519 agrees: 4a5d9d5ba4ce2de1728e3bf480350f25",
                "HKDF agrees: 3cb25f25faacd57a90434f64d0362f2a",
                "Poly1305 tag agrees: 1ae10b594f09e26a7e902ecbd0600691");
    }

    @Test
    void oneWrongByteIsReportedAlsoBehindThePrintedPart() throws GeneralSecurityException {
        byte[] found = new byte[20];
        String expected = "00".repeat(19) + "01";

        assertThat(printed(() -> TestVectors.check("zeros", found, expected)))
                .containsExactly("zeros DIFFERS: " + "00".repeat(16));
    }

    private interface Run {
        void run() throws GeneralSecurityException;
    }

    private static java.util.List<String> printed(Run run) throws GeneralSecurityException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            run.run();
        } finally {
            System.setOut(original);
        }
        return bytes.toString(StandardCharsets.UTF_8).lines().toList();
    }
}
