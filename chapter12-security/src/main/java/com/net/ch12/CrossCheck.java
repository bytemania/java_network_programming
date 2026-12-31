package com.net.ch12;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

/** The JDK on one side, Bouncy Castle on the other. Do they agree? */
public class CrossCheck {

    static void main() throws GeneralSecurityException {
        exchange("X25519, JDK to BC", new X25519Exchange(), new BcX25519Exchange());
        exchange("X25519, BC to JDK", new BcX25519Exchange(), new X25519Exchange());
        exchange("ML-KEM, JDK to BC", new MlKemExchange(), new BcMlKemExchange());
        exchange("ML-KEM, BC to JDK", new BcMlKemExchange(), new MlKemExchange());
        exchange("hybrid, JDK to BC",
                new HybridExchange(new MlKemExchange(), new X25519Exchange()),
                new HybridExchange(new BcMlKemExchange(), new BcX25519Exchange()));
        signature("Ed25519");
        signature("ML-DSA-65");
    }

    /** One exchange between the two sides, and whether their secrets are equal. */
    static void exchange(String name, KeyExchange client, KeyExchange server)
            throws GeneralSecurityException {
        byte[] offer = client.offer();
        KeyExchange.Answer answer = server.accept(offer);
        byte[] secret = client.finish(answer.reply());
        IO.println("%s: offer %4d, reply %4d, secret %2d bytes, %s".formatted(name,
                offer.length, answer.reply().length, secret.length,
                Arrays.equals(secret, answer.secret()) ? "the same" : "DIFFERENT"));
    }

    /** The JDK signs, and Bouncy Castle checks. */
    static void signature(String algorithm) throws GeneralSecurityException {
        BouncyCastleProvider bc = new BouncyCastleProvider();
        Identity shop = Identity.create("shop", algorithm);
        byte[] hash = new byte[32];
        byte[] signed = shop.sign("server", hash);
        PublicKey key = KeyFactory.getInstance(algorithm, bc).generatePublic(
                new X509EncodedKeySpec(shop.keys().getPublic().getEncoded()));
        Signature check = Signature.getInstance(algorithm, bc);
        check.initVerify(key);
        check.update("server".getBytes(StandardCharsets.UTF_8));
        check.update(hash);
        IO.println("%s: signature %d bytes, BC says %s".formatted(algorithm,
                signed.length, check.verify(signed) ? "valid" : "INVALID"));
    }
}
