package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import org.junit.jupiter.api.Test;

class ClientKeyTest {

    private static String key(String address) {
        return ClientKey.of(InetAddress.ofLiteral(address));
    }

    @Test
    void anIpv4AddressCountsWhole() {
        assertThat(key("192.0.2.7")).isEqualTo("c0000207").isNotEqualTo(key("192.0.2.8"));
        assertThat(key("::ffff:192.0.2.7")).isEqualTo("c0000207");
    }

    @Test
    void anIpv6AddressCountsByItsNetworkOf64Bits() {
        assertThat(key("2001:db8:1:2::1")).isEqualTo("20010db800010002")
                .isEqualTo(key("2001:db8:1:2:ffff:ffff:ffff:ffff"))
                .isNotEqualTo(key("2001:db8:1:3::1"));
    }

    @Test
    void printsOneNameForEachExample() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            ClientKey.main();
        } finally {
            System.setOut(console);
        }
        assertThat(bytes.toString().lines()).hasSize(5)
                .first().asString().matches("192\\.0\\.2\\.7 +c0000207");
    }
}
