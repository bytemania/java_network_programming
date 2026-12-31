package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.GeneralSecurityException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IdentityTest {

    private static final byte[] HASH = {1, 2, 3};

    @ParameterizedTest
    @ValueSource(strings = {"Ed25519", "ML-DSA-65"})
    void onlyTheSameKeyRoleAndHashPass(String algorithm) throws GeneralSecurityException {
        Identity shop = Identity.create("shop", algorithm);
        Identity mallory = Identity.create("mallory", algorithm);
        byte[] signed = shop.sign("server", HASH);

        assertThatCode(() -> Identity.check(shop.keys().getPublic(), "server", HASH, signed))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> Identity.check(mallory.keys().getPublic(), "server", HASH,
                signed)).hasMessage("not the expected partner");
        // her own signature, sent back as the other side's
        assertThatThrownBy(() -> Identity.check(shop.keys().getPublic(), "client", HASH,
                signed)).isInstanceOf(GeneralSecurityException.class);
        assertThatThrownBy(() -> Identity.check(shop.keys().getPublic(), "server",
                new byte[] {1, 2, 4}, signed)).isInstanceOf(GeneralSecurityException.class);
    }
}
