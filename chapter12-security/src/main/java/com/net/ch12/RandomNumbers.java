package com.net.ch12;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HexFormat;
import org.bouncycastle.crypto.digests.SHA256Digest;
import org.bouncycastle.crypto.macs.HMac;
import org.bouncycastle.crypto.prng.EntropySource;
import org.bouncycastle.crypto.prng.EntropySourceProvider;
import org.bouncycastle.crypto.prng.SP800SecureRandomBuilder;

/** A generator is a machine: the same seed gives the same "random" keys. */
public class RandomNumbers {

    static void main() {
        EntropySourceProvider bad = bits -> new FixedEntropy(bits);
        show("fixed seed", new SP800SecureRandomBuilder(bad));
        show("fixed seed", new SP800SecureRandomBuilder(bad));
        show("real seed", new SP800SecureRandomBuilder());
        show("real seed", new SP800SecureRandomBuilder());
    }

    /** Builds a generator and prints its first 16 bytes. */
    static void show(String name, SP800SecureRandomBuilder builder) {
        SecureRandom random = builder
                .setPersonalizationString("tea shop".getBytes(StandardCharsets.UTF_8))
                .buildHMAC(new HMac(new SHA256Digest()), null, false);
        byte[] key = new byte[16];
        random.nextBytes(key);
        IO.println(name + ": " + HexFormat.of().formatHex(key));
    }

    /** Good for a test that must be repeated. In a real program, a disaster. */
    record FixedEntropy(int entropySize) implements EntropySource {

        @Override
        public byte[] getEntropy() {
            return new byte[(entropySize + 7) / 8];
        }

        @Override
        public boolean isPredictionResistant() {
            return false;
        }
    }
}
