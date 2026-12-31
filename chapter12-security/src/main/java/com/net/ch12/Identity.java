package com.net.ch12;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.Signature;

/** A name and a key pair for signatures, kept for years. */
record Identity(String name, KeyPair keys) {

    /** The algorithm is Ed25519 or ML-DSA-65. */
    static Identity create(String name, String algorithm)
            throws GeneralSecurityException {
        return new Identity(name,
                KeyPairGenerator.getInstance(algorithm).generateKeyPair());
    }

    /** Signs the role and the hash with the private key. */
    byte[] sign(String role, byte[] hash) throws GeneralSecurityException {
        Signature signature = Signature.getInstance(keys.getPrivate().getAlgorithm());
        signature.initSign(keys.getPrivate());
        signature.update(role.getBytes(StandardCharsets.UTF_8));
        signature.update(hash);
        return signature.sign();
    }

    /** Throws if this key did not sign exactly this role and hash. */
    static void check(PublicKey key, String role, byte[] hash, byte[] signed)
            throws GeneralSecurityException {
        Signature signature = Signature.getInstance(key.getAlgorithm());
        signature.initVerify(key);
        signature.update(role.getBytes(StandardCharsets.UTF_8));
        signature.update(hash);
        if (!signature.verify(signed)) {
            throw new GeneralSecurityException("not the expected partner");
        }
    }
}
