package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class KeyExchangeTest {

    @ParameterizedTest
    @CsvSource({"x25519, 32, 32, 32", "hybrid, 1216, 1120, 64"})
    void bothSidesGetTheSameSecret(String name, int offerSize, int replySize, int secretSize)
            throws GeneralSecurityException {
        KeyExchange client = KeyExchange.of(name);

        byte[] offer = client.offer();
        KeyExchange.Answer answer = KeyExchange.of(name).accept(offer);
        byte[] secret = client.finish(answer.reply());

        assertThat(offer).hasSize(offerSize);
        assertThat(answer.reply()).hasSize(replySize);
        assertThat(secret).hasSize(secretSize).isEqualTo(answer.secret());
    }

    @Test
    void anUnknownNameIsRefused() {
        assertThatThrownBy(() -> KeyExchange.of("rsa"))
                .isInstanceOf(GeneralSecurityException.class)
                .hasMessage("unknown exchange rsa");
    }

    @Test
    void x25519RefusesAWrongLengthAndTheKeyOfZeros() throws GeneralSecurityException {
        KeyExchange exchange = KeyExchange.of("x25519");

        assertThatThrownBy(() -> exchange.finish(new byte[31]))
                .isInstanceOf(InvalidKeyException.class);
        assertThatThrownBy(() -> exchange.finish(new byte[32]))     // small order
                .isInstanceOf(InvalidKeyException.class);
    }

    @Test
    void mlKemRefusesAWrongLength() {
        assertThatThrownBy(() -> new MlKemExchange().accept(new byte[1183]))
                .isInstanceOf(InvalidKeyException.class);
    }

    /** ML-KEM never says that a box is wrong: the secrets only differ. */
    @Test
    void aDamagedReplyGivesAnotherSecretWithoutAnError() throws GeneralSecurityException {
        KeyExchange client = new MlKemExchange();
        KeyExchange.Answer answer = new MlKemExchange().accept(client.offer());
        byte[] damaged = answer.reply().clone();
        damaged[0] ^= 1;

        assertThat(client.finish(damaged)).hasSize(32).isNotEqualTo(answer.secret());
    }

    @Test
    void theHybridJoinsAndCutsAtTheLast32Bytes() throws GeneralSecurityException {
        byte[] both = HybridExchange.join(new byte[] {1, 2}, new byte[32]);

        assertThat(HybridExchange.head(both)).containsExactly(1, 2);
        assertThat(HybridExchange.tail(both)).hasSize(32).containsOnly(0);
        assertThatThrownBy(() -> HybridExchange.head(new byte[32]))
                .isInstanceOf(InvalidKeyException.class);
    }
}
