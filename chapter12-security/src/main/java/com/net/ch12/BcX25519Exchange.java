package com.net.ch12;

import java.security.SecureRandom;
import org.bouncycastle.crypto.agreement.X25519Agreement;
import org.bouncycastle.crypto.params.X25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.X25519PublicKeyParameters;

/** X25519 with Bouncy Castle. The keys are raw bytes from the start. */
final class BcX25519Exchange implements KeyExchange {

    private final X25519PrivateKeyParameters key =
            new X25519PrivateKeyParameters(new SecureRandom());

    @Override
    public byte[] offer() {
        return key.generatePublicKey().getEncoded();
    }

    @Override
    public Answer accept(byte[] offer) {
        return new Answer(offer(), finish(offer));
    }

    @Override
    public byte[] finish(byte[] reply) {
        X25519Agreement agreement = new X25519Agreement();
        agreement.init(key);
        byte[] secret = new byte[agreement.getAgreementSize()];
        agreement.calculateAgreement(new X25519PublicKeyParameters(reply), secret, 0);
        return secret;
    }
}
