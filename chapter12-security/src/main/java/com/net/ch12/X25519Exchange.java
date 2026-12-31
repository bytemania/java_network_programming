package com.net.ch12;

import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.HexFormat;
import javax.crypto.KeyAgreement;

/** X25519 with the JDK. A public key on the wire is 32 bytes (RFC 7748). */
final class X25519Exchange implements KeyExchange {

    /** The JDK wants these 12 bytes of DER in front of the key (RFC 8410). */
    private static final String DER = "302a300506032b656e032100";

    private final KeyPair pair =
            KeyPairGenerator.getInstance("X25519").generateKeyPair();

    X25519Exchange() throws GeneralSecurityException {
    }

    @Override
    public byte[] offer() {
        byte[] der = pair.getPublic().getEncoded();
        return Arrays.copyOfRange(der, der.length - 32, der.length);
    }

    @Override
    public Answer accept(byte[] offer) throws GeneralSecurityException {
        return new Answer(offer(), finish(offer));       // both sides do the same
    }

    @Override
    public byte[] finish(byte[] reply) throws GeneralSecurityException {
        if (reply.length != 32) {
            throw new InvalidKeyException("not an X25519 key");
        }
        byte[] der = HexFormat.of().parseHex(DER + HexFormat.of().formatHex(reply));
        KeyAgreement agreement = KeyAgreement.getInstance("X25519");
        agreement.init(pair.getPrivate());
        agreement.doPhase(KeyFactory.getInstance("X25519")
                .generatePublic(new X509EncodedKeySpec(der)), true);
        return agreement.generateSecret();
    }
}
