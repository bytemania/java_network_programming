package com.net.ch12;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.KDF;
import javax.crypto.spec.HKDFParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.bouncycastle.crypto.agreement.X25519Agreement;
import org.bouncycastle.crypto.params.X25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.X25519PublicKeyParameters;

/** The examples that the RFCs print, calculated again. */
public class TestVectors {

    static void main() throws GeneralSecurityException {
        X25519Agreement x = new X25519Agreement();       // RFC 7748, Section 6.1
        x.init(new X25519PrivateKeyParameters(hex("77076d0a7318a57d3c16c17251b26645"
                + "df4c2f87ebc0992ab177fba51db92c2a")));
        byte[] secret = new byte[32];
        x.calculateAgreement(new X25519PublicKeyParameters(hex(
                "de9edb7d7b7dc1b4d35b61c2ece435373f8343c85b78674dadfc7e146f882b4f")),
                secret, 0);
        check("X25519", secret,
                "4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742");
        byte[] okm = KDF.getInstance("HKDF-SHA256").deriveData(  // RFC 5869, A.1
                HKDFParameterSpec.ofExtract().addIKM(hex("0b".repeat(22)))
                        .addSalt(hex("000102030405060708090a0b0c"))
                        .thenExpand(hex("f0f1f2f3f4f5f6f7f8f9"), 42));
        check("HKDF", okm, "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56"
                + "ecc4c5bf34007208d5b887185865");
        Cipher c = Cipher.getInstance("ChaCha20-Poly1305");      // RFC 8439, 2.8.2
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(hex("808182838485868788898a8b"
                + "8c8d8e8f909192939495969798999a9b9c9d9e9f"), "ChaCha20"),
                new IvParameterSpec(hex("070000004041424344454647")));
        c.updateAAD(hex("50515253c0c1c2c3c4c5c6c7"));
        byte[] sealed = c.doFinal(("Ladies and Gentlemen of the class of '99: If I "
                + "could offer you only one tip for the future, sunscreen would be "
                + "it.").getBytes(StandardCharsets.UTF_8));
        check("Poly1305 tag", java.util.Arrays.copyOfRange(sealed, sealed.length - 16,
                sealed.length), "1ae10b594f09e26a7e902ecbd0600691");
    }

    /** Compares all bytes, and shows the first 16 of them. */
    static void check(String name, byte[] found, String expected) {
        String hex = HexFormat.of().formatHex(found);
        IO.println(name + (hex.equals(expected) ? " agrees: " : " DIFFERS: ")
                + hex.substring(0, 32));
    }

    static byte[] hex(String text) {
        return HexFormat.of().parseHex(text);
    }
}
