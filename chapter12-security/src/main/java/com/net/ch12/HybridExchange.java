package com.net.ch12;

import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.util.Arrays;

/** ML-KEM-768 and X25519 together. An attacker must break both of them. */
record HybridExchange(KeyExchange kem, KeyExchange curve) implements KeyExchange {

    static final int CURVE = 32;                         // the last bytes are X25519

    @Override
    public byte[] offer() throws GeneralSecurityException {
        return join(kem.offer(), curve.offer());
    }

    @Override
    public Answer accept(byte[] offer) throws GeneralSecurityException {
        Answer first = kem.accept(head(offer));
        Answer second = curve.accept(tail(offer));
        return new Answer(join(first.reply(), second.reply()),
                join(first.secret(), second.secret()));
    }

    @Override
    public byte[] finish(byte[] reply) throws GeneralSecurityException {
        return join(kem.finish(head(reply)), curve.finish(tail(reply)));
    }

    /** a followed by b. */
    static byte[] join(byte[] a, byte[] b) {
        byte[] both = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, both, a.length, b.length);
        return both;
    }

    /** Everything in front of the X25519 part. */
    static byte[] head(byte[] both) throws InvalidKeyException {
        if (both.length <= CURVE) {
            throw new InvalidKeyException("too short");
        }
        return Arrays.copyOf(both, both.length - CURVE);
    }

    /** The X25519 part: the last 32 bytes. */
    static byte[] tail(byte[] both) {
        return Arrays.copyOfRange(both, both.length - CURVE, both.length);
    }
}
