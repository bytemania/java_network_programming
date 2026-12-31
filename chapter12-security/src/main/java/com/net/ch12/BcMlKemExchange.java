package com.net.ch12;

import java.security.SecureRandom;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.SecretWithEncapsulation;
import org.bouncycastle.crypto.generators.MLKEMKeyPairGenerator;
import org.bouncycastle.crypto.kems.MLKEMExtractor;
import org.bouncycastle.crypto.kems.MLKEMGenerator;
import org.bouncycastle.crypto.params.MLKEMKeyGenerationParameters;
import org.bouncycastle.crypto.params.MLKEMParameters;
import org.bouncycastle.crypto.params.MLKEMPrivateKeyParameters;
import org.bouncycastle.crypto.params.MLKEMPublicKeyParameters;

/** ML-KEM-768 with the lightweight API of Bouncy Castle. */
final class BcMlKemExchange implements KeyExchange {

    private static final MLKEMParameters SET = MLKEMParameters.ml_kem_768;
    private final SecureRandom random = new SecureRandom();
    private MLKEMPrivateKeyParameters key;

    @Override
    public byte[] offer() {
        MLKEMKeyPairGenerator generator = new MLKEMKeyPairGenerator();
        generator.init(new MLKEMKeyGenerationParameters(random, SET));
        AsymmetricCipherKeyPair pair = generator.generateKeyPair();
        key = (MLKEMPrivateKeyParameters) pair.getPrivate();
        return ((MLKEMPublicKeyParameters) pair.getPublic()).getEncoded();
    }

    @Override
    public Answer accept(byte[] offer) {
        SecretWithEncapsulation box = new MLKEMGenerator(random)
                .generateEncapsulated(new MLKEMPublicKeyParameters(SET, offer));
        return new Answer(box.getEncapsulation(), box.getSecret());
    }

    @Override
    public byte[] finish(byte[] reply) {
        return new MLKEMExtractor(key).extractSecret(reply);
    }
}
