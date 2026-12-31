package com.net.ch12;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Provider;
import java.security.Security;
import java.security.Signature;
import java.util.Arrays;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

/** One signature and one check, with the JDK and with Bouncy Castle. */
public class SignatureCost {

    static final int ROUNDS = 1_200;

    static void main() throws Exception {
        Provider bc = new BouncyCastleProvider();
        for (int pass = 1; pass <= 3; pass++) {          // two of them: warm-up
            boolean print = pass == 3;
            measure(print, "Ed25519", "JDK", Security.getProvider("SunEC"));
            measure(print, "Ed25519", "BC", bc);
            measure(print, "ML-DSA-65", "JDK", Security.getProvider("SUN"));
            measure(print, "ML-DSA-65", "BC", bc);
        }
    }

    /** The median time to sign and to check 32 bytes with this provider. */
    static void measure(boolean print, String algorithm, String name,
            Provider provider) throws Exception {
        KeyPair keys = KeyPairGenerator.getInstance(algorithm, provider)
                .generateKeyPair();
        Signature signature = Signature.getInstance(algorithm, provider);
        byte[] hash = new byte[32];
        long[] sign = new long[ROUNDS], check = new long[ROUNDS];
        for (int i = 0; i < ROUNDS; i++) {
            long start = System.nanoTime();
            signature.initSign(keys.getPrivate());
            signature.update(hash);
            byte[] signed = signature.sign();
            long middle = System.nanoTime();
            signature.initVerify(keys.getPublic());
            signature.update(hash);
            if (!signature.verify(signed)) {
                throw new IllegalStateException("not valid");
            }
            sign[i] = middle - start;
            check[i] = System.nanoTime() - middle;
        }
        Arrays.sort(sign);
        Arrays.sort(check);
        if (print) {
            IO.println("%-9s with %-3s  sign %.2f ms, check %.2f ms".formatted(
                    algorithm, name, sign[ROUNDS / 2] / 1e6, check[ROUNDS / 2] / 1e6));
        }
    }
}
