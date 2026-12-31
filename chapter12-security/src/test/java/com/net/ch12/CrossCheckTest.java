package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

import org.junit.jupiter.api.Test;

class CrossCheckTest {

    /** The lines of the book. */
    @Test
    void theTwoLibrariesAgree() throws GeneralSecurityException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            CrossCheck.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "X25519, JDK to BC: offer   32, reply   32, secret 32 bytes, the same",
                "X25519, BC to JDK: offer   32, reply   32, secret 32 bytes, the same",
                "ML-KEM, JDK to BC: offer 1184, reply 1088, secret 32 bytes, the same",
                "ML-KEM, BC to JDK: offer 1184, reply 1088, secret 32 bytes, the same",
                "hybrid, JDK to BC: offer 1216, reply 1120, secret 64 bytes, the same",
                "Ed25519: signature 64 bytes, BC says valid",
                "ML-DSA-65: signature 3309 bytes, BC says valid");
    }
}
