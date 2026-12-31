package com.net.ch12;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.util.HexFormat;
import javax.crypto.KDF;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.HKDFParameterSpec;

/** Two sides send a public key each, and then have the same secret. */
public class FirstKey {

    static void main() throws GeneralSecurityException {
        KeyPair anna = newPair();
        KeyPair shop = newPair();
        // Only the two public keys travel over the network.
        byte[] atAnna = secret(anna, shop.getPublic());
        byte[] atShop = secret(shop, anna.getPublic());
        IO.println("anna: " + HexFormat.of().formatHex(atAnna, 0, 16));
        IO.println("shop: " + HexFormat.of().formatHex(atShop, 0, 16));
    }

    /** A new pair for each connection. */
    static KeyPair newPair() throws GeneralSecurityException {
        return KeyPairGenerator.getInstance("X25519").generateKeyPair();
    }

    /** 44 bytes for a FrameCipher. */
    static byte[] secret(KeyPair mine, PublicKey other)
            throws GeneralSecurityException {
        KeyAgreement agreement = KeyAgreement.getInstance("X25519");
        agreement.init(mine.getPrivate());
        agreement.doPhase(other, true);
        KDF hkdf = KDF.getInstance("HKDF-SHA256");
        return hkdf.deriveData(HKDFParameterSpec.ofExtract()
                .addIKM(agreement.generateSecret())
                .thenExpand("first key".getBytes(), 44));
    }
}
