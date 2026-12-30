package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.InvalidCipherTextException;
import org.bouncycastle.crypto.hpke.HPKEContext;
import org.bouncycastle.crypto.hpke.HPKEContextWithEncapsulation;
import org.junit.jupiter.api.Test;

class SealedCaptureTest {

    private final AsymmetricCipherKeyPair investigator =
            SealedCapture.hpke().generatePrivateKey();
    private final HPKEContextWithEncapsulation writer =
            SealedCapture.hpke().setupBaseS(investigator.getPublic(), SealedCapture.INFO);

    @Test
    void theProgramOpensItsRecordsAndNoticesTheMissingOne() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            SealedCapture.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8)).containsSubsequence(
                "in the file:", "opened: user=bob, pin=4711",
                "a record is missing: mac check in ChaCha20Poly1305 failed")
                .doesNotContain("\nuser=bob");
    }

    @Test
    void theSameTextNeverLooksTheSameTwice() throws Exception {
        byte[] first = seal("pin=4711");
        byte[] second = seal("pin=4711");

        assertThat(first).hasSize("pin=4711".length() + 16).isNotEqualTo(second);
    }

    @Test
    void aChangedRecordIsRejected() throws Exception {
        byte[] record = seal("user=bob");
        record[0] ^= 1;

        assertThatThrownBy(() -> reader(investigator).open(SealedCapture.NONE, record))
                .isInstanceOf(InvalidCipherTextException.class);
    }

    @Test
    void anotherPrivateKeyCannotOpenTheRecord() throws Exception {
        byte[] record = seal("user=bob");
        HPKEContext stranger = reader(SealedCapture.hpke().generatePrivateKey());

        assertThatThrownBy(() -> stranger.open(SealedCapture.NONE, record))
                .isInstanceOf(InvalidCipherTextException.class);
    }

    /** The first of the two limits in the book: a cut at the end goes unnoticed. */
    @Test
    void recordsCutOffAtTheEndAreNotNoticed() throws Exception {
        byte[] first = seal("user=bob");
        seal("pin=4711");                        // never reaches the reader

        assertThat(SealedCapture.text(reader(investigator).open(SealedCapture.NONE, first)))
                .isEqualTo("user=bob");
    }

    private byte[] seal(String text) throws InvalidCipherTextException {
        return writer.seal(SealedCapture.NONE, SealedCapture.bytes(text));
    }

    private HPKEContext reader(AsymmetricCipherKeyPair key) {
        return SealedCapture.hpke()
                .setupBaseR(writer.getEncapsulation(), key, SealedCapture.INFO);
    }
}
