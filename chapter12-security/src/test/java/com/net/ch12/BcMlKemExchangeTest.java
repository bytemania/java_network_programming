package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.GeneralSecurityException;

import org.junit.jupiter.api.Test;

class BcMlKemExchangeTest {

    @Test
    void bothSidesGetTheSameSecret() throws GeneralSecurityException {
        same(new BcMlKemExchange(), new BcMlKemExchange());
    }

    /** The bytes on the wire are those of FIPS 203, so the two libraries fit together. */
    @Test
    void talksWithTheJdkInBothDirections() throws GeneralSecurityException {
        same(new BcMlKemExchange(), new MlKemExchange());
        same(new MlKemExchange(), new BcMlKemExchange());
    }

    @Test
    void aDamagedReplyGivesAnotherSecretWithoutAnError() throws GeneralSecurityException {
        KeyExchange client = new BcMlKemExchange();
        KeyExchange.Answer answer = new BcMlKemExchange().accept(client.offer());
        byte[] damaged = answer.reply().clone();
        damaged[0] ^= 1;

        assertThat(client.finish(damaged)).hasSize(32).isNotEqualTo(answer.secret());
    }

    private static void same(KeyExchange client, KeyExchange server)
            throws GeneralSecurityException {
        byte[] offer = client.offer();
        KeyExchange.Answer answer = server.accept(offer);

        assertThat(offer).hasSize(1184);
        assertThat(answer.reply()).hasSize(1088);
        assertThat(client.finish(answer.reply())).hasSize(32).isEqualTo(answer.secret());
    }
}
