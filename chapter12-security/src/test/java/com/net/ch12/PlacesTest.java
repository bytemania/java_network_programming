package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class PlacesTest {

    @Test
    void limitsEachClientAndAllTogether() {
        Places places = new Places(3, 2);

        assertThat(places.enter("a")).isTrue();
        assertThat(places.enter("a")).isTrue();
        assertThat(places.enter("a")).isFalse();             // its own limit
        assertThat(places.enter("b")).isTrue();
        assertThat(places.enter("c")).isFalse();             // no place at all

        places.leave("a");
        assertThat(places.enter("c")).isTrue();
    }

    @Test
    void namesAnIPv4AddressWholeAndAnIPv6AddressByItsNetwork() {
        assertThat(name("192.0.2.1")).isEqualTo("c0000201").isNotEqualTo(name("192.0.2.2"));
        assertThat(name("2001:db8:1:2::1")).isEqualTo("20010db800010002")
                .isEqualTo(name("2001:db8:1:2:ffff::9"))
                .isNotEqualTo(name("2001:db8:1:3::1"));
    }

    @Test
    void printsTheLinesOfTheBook() {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            Places.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "20 places for each client: the attacker has 20,  0 of 10 customers get in",
                " 4 places for each client: the attacker has  4, 10 of 10 customers get in");
    }

    private static String name(String address) {
        return Places.name(InetAddress.ofLiteral(address));
    }
}
