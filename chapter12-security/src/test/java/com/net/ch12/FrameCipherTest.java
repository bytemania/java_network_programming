package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.AEADBadTagException;

import org.junit.jupiter.api.Test;

class FrameCipherTest {

    private static final byte[] TEXT = "two cups of tea".getBytes(StandardCharsets.UTF_8);

    @Test
    void theOtherSideOpensTheFramesInTheirOrder() throws GeneralSecurityException {
        byte[] secret = secret();
        FrameCipher sender = new FrameCipher(secret);
        FrameCipher receiver = new FrameCipher(secret);

        byte[] first = sender.seal(TEXT);
        byte[] second = sender.seal(TEXT);

        assertThat(first).hasSize(FrameCipher.HEAD + TEXT.length + FrameCipher.TAG)
                .isNotEqualTo(second);                       // another nonce
        assertThat(receiver.open(first)).isEqualTo(TEXT);
        assertThat(receiver.open(second)).isEqualTo(TEXT);
    }

    @Test
    void oneChangedBitAnywhereIsRefused() throws GeneralSecurityException {
        byte[] secret = secret();
        byte[] frame = new FrameCipher(secret).seal(TEXT);

        for (int i = 0; i < frame.length; i++) {             // also in the length
            byte[] changed = frame.clone();
            changed[i] ^= 1;
            FrameCipher receiver = new FrameCipher(secret);
            assertThatThrownBy(() -> receiver.open(changed))
                    .isInstanceOf(AEADBadTagException.class);
        }
    }

    @Test
    void aFrameOutOfOrderIsRefused() throws GeneralSecurityException {
        byte[] secret = secret();
        FrameCipher sender = new FrameCipher(secret);
        sender.seal(TEXT);
        byte[] second = sender.seal(TEXT);

        assertThatThrownBy(() -> new FrameCipher(secret).open(second))
                .isInstanceOf(AEADBadTagException.class);
    }

    private static byte[] secret() {
        byte[] secret = new byte[44];
        new SecureRandom().nextBytes(secret);
        return secret;
    }
}
