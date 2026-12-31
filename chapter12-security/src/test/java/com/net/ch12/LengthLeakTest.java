package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

import org.junit.jupiter.api.Test;

class LengthLeakTest {

    @Test
    void theLengthBetraysThePageUntilItIsPadded() throws GeneralSecurityException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            LengthLeak.main();
        } finally {
            System.setOut(original);
        }

        String any = "  a frame of 276 bytes: Assam or Darjeeling or Earl Grey or Sleep well";
        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "as it is",
                "  a frame of  79 bytes: Assam",
                "  a frame of  53 bytes: Darjeeling",
                "  a frame of  65 bytes: Earl Grey",
                "  a frame of  98 bytes: Sleep well",
                "padded", any, any, any, any);
    }

    @Test
    void paddingFillsWithZerosUpToAMultipleOfTheBlock() {
        byte[] plain = LengthLeak.page("Darjeeling", 1);
        byte[] padded = LengthLeak.page("Darjeeling", 256);

        assertThat(padded).hasSize(256).startsWith(plain);
        assertThat(padded[plain.length]).isZero();
        assertThat(LengthLeak.page("Darjeeling", plain.length)).isEqualTo(plain);
    }
}
