package com.net.ch12;

import java.security.GeneralSecurityException;

/** One offer, one reply, and then both sides have the same secret. Use it once. */
interface KeyExchange {

    /** The client makes a key pair and sends the public key. */
    byte[] offer() throws GeneralSecurityException;

    /** The server answers an offer, and has the secret. */
    Answer accept(byte[] offer) throws GeneralSecurityException;

    /** The client reads the reply, and has the secret too. */
    byte[] finish(byte[] reply) throws GeneralSecurityException;

    /** What the server sends back, and the secret that it keeps. */
    record Answer(byte[] reply, byte[] secret) { }

    /** A new exchange by its name in the handshake. */
    static KeyExchange of(String name) throws GeneralSecurityException {
        return switch (name) {
            case "x25519" -> new X25519Exchange();
            case "hybrid" -> new HybridExchange(new MlKemExchange(),
                    new X25519Exchange());
            default -> throw new GeneralSecurityException("unknown exchange " + name);
        };
    }
}
