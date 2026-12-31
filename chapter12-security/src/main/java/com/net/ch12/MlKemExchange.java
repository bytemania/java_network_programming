package com.net.ch12;

import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.HexFormat;
import javax.crypto.KEM;

/** ML-KEM-768 with the JDK. The public key has 1184 bytes (FIPS 203). */
final class MlKemExchange implements KeyExchange {

    private static final String DER = "308204b2300b0609608648016503040402038204a100";

    private KeyPair pair;                                // only the client needs one

    @Override
    public byte[] offer() throws GeneralSecurityException {
        pair = KeyPairGenerator.getInstance("ML-KEM-768").generateKeyPair();
        byte[] der = pair.getPublic().getEncoded();
        return Arrays.copyOfRange(der, der.length - 1184, der.length);
    }

    @Override
    public Answer accept(byte[] offer) throws GeneralSecurityException {
        if (offer.length != 1184) {
            throw new InvalidKeyException("not an ML-KEM-768 key");
        }
        byte[] der = HexFormat.of().parseHex(DER + HexFormat.of().formatHex(offer));
        PublicKey key = KeyFactory.getInstance("ML-KEM-768")
                .generatePublic(new X509EncodedKeySpec(der));
        KEM.Encapsulated box = KEM.getInstance("ML-KEM-768")
                .newEncapsulator(key).encapsulate();
        return new Answer(box.encapsulation(), box.key().getEncoded());
    }

    @Override
    public byte[] finish(byte[] reply) throws GeneralSecurityException {
        return KEM.getInstance("ML-KEM-768").newDecapsulator(pair.getPrivate())
                .decapsulate(reply).getEncoded();
    }
}
