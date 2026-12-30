package com.net.ch9;

import java.nio.charset.StandardCharsets;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.InvalidCipherTextException;
import org.bouncycastle.crypto.hpke.HPKE;
import org.bouncycastle.crypto.hpke.HPKEContextWithEncapsulation;

/** A capture that the server can write but not read (HPKE, RFC 9180). */
public class SealedCapture {

    static final byte[] INFO = bytes("capture v1");
    static final byte[] NONE = new byte[0];

    static HPKE hpke() {
        return new HPKE(HPKE.mode_base, HPKE.kem_X25519_SHA256,
                HPKE.kdf_HKDF_SHA256, HPKE.aead_CHACHA20_POLY1305);
    }

    static void main() throws Exception {
        AsymmetricCipherKeyPair investigator = hpke().generatePrivateKey();

        // On the server: only the public key is there
        HPKEContextWithEncapsulation writer =
                hpke().setupBaseS(investigator.getPublic(), INFO);
        byte[] first = writer.seal(NONE, bytes("user=bob"));
        byte[] second = writer.seal(NONE, bytes("pin=4711"));
        IO.print("in the file:\n" + HexDump.of(first, first.length)
                + HexDump.of(second, second.length));

        // At the desk of the investigator
        var reader = hpke().setupBaseR(writer.getEncapsulation(), investigator, INFO);
        IO.println("opened: " + text(reader.open(NONE, first))
                + ", " + text(reader.open(NONE, second)));

        // Somebody has removed the first record
        reader = hpke().setupBaseR(writer.getEncapsulation(), investigator, INFO);
        try {
            IO.println(text(reader.open(NONE, second)));
        } catch (InvalidCipherTextException e) {
            IO.println("a record is missing: " + e.getMessage());
        }
    }

    static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    static String text(byte[] data) {
        return new String(data, StandardCharsets.UTF_8);
    }
}
