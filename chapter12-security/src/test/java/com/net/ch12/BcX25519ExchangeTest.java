package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.GeneralSecurityException;

import org.junit.jupiter.api.Test;

class BcX25519ExchangeTest {

    @Test
    void talksWithItselfAndWithTheJdkInBothDirections() throws GeneralSecurityException {
        same(new BcX25519Exchange(), new BcX25519Exchange());
        same(new BcX25519Exchange(), new X25519Exchange());
        same(new X25519Exchange(), new BcX25519Exchange());
    }

    /** Unchecked exceptions, unlike the JDK's InvalidKeyException. */
    @Test
    void refusesBadKeysWithOtherExceptionsThanTheJdk() {
        KeyExchange exchange = new BcX25519Exchange();

        assertThatThrownBy(() -> exchange.finish(new byte[31]))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> exchange.finish(new byte[32]))     // small order
                .isInstanceOf(IllegalStateException.class);
    }

    private static void same(KeyExchange client, KeyExchange server)
            throws GeneralSecurityException {
        byte[] offer = client.offer();
        KeyExchange.Answer answer = server.accept(offer);

        assertThat(offer).hasSize(32);
        assertThat(answer.reply()).hasSize(32);
        assertThat(client.finish(answer.reply())).hasSize(32).isEqualTo(answer.secret());
    }
}
