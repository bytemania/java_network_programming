package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.GeneralSecurityException;
import java.security.KeyPair;

import org.junit.jupiter.api.Test;

class FirstKeyTest {

    @Test
    void bothSidesCalculateTheSame44Bytes() throws GeneralSecurityException {
        KeyPair anna = FirstKey.newPair();
        KeyPair shop = FirstKey.newPair();

        byte[] atAnna = FirstKey.secret(anna, shop.getPublic());

        assertThat(atAnna).hasSize(44)
                .isEqualTo(FirstKey.secret(shop, anna.getPublic()));
    }

    @Test
    void anotherPartnerOrAnotherConnectionGivesAnotherSecret()
            throws GeneralSecurityException {
        KeyPair anna = FirstKey.newPair();
        KeyPair shop = FirstKey.newPair();
        KeyPair mallory = FirstKey.newPair();

        byte[] withShop = FirstKey.secret(anna, shop.getPublic());

        assertThat(FirstKey.secret(anna, mallory.getPublic())).isNotEqualTo(withShop);
        assertThat(FirstKey.secret(FirstKey.newPair(), shop.getPublic()))
                .isNotEqualTo(withShop);
    }
}
