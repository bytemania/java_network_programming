package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SignedOrderTest {

    @Test
    void theJdkAcceptsTheSignatureAndRefusesAChangedOrder(@TempDir Path folder)
            throws Exception {
        SignedOrder.main(new String[] {folder.toString()});

        byte[] order = Files.readAllBytes(folder.resolve("order.der"));
        byte[] signature = Files.readAllBytes(folder.resolve("order.sig"));
        PublicKey key = KeyFactory.getInstance("Ed25519").generatePublic(
                new X509EncodedKeySpec(Files.readAllBytes(folder.resolve("shop.pub"))));

        assertThat(order).hasSize(24);
        assertThat(verifies(key, order, signature)).isTrue();
        order[order.length - 1]++;
        assertThat(verifies(key, order, signature)).isFalse();
    }

    private static boolean verifies(PublicKey key, byte[] data, byte[] signature)
            throws Exception {
        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(key);
        verifier.update(data);
        return verifier.verify(signature);
    }
}
