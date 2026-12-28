package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HexFormat;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class HashRingTest {

    /** The key 00 01 ... 0f of the SipHash reference vectors. */
    private static final byte[] KEY =
            HexFormat.of().parseHex("000102030405060708090a0b0c0d0e0f");

    private static HashRing ring(int points, int servers) {
        HashRing ring = new HashRing(KEY, points);
        for (int s = 1; s <= servers; s++) {
            ring.add("server-" + s);
        }
        return ring;
    }

    /** The characters 00, 01, ...: the messages of the reference vectors. */
    private static String message(int length) {
        return IntStream.range(0, length)
                .collect(StringBuilder::new, (b, i) -> b.append((char) i), StringBuilder::append)
                .toString();
    }

    @Test
    void theHashMatchesTheReferenceVectorsOfSipHash24() {
        HashRing ring = ring(0, 0);
        assertThat(ring.hash(message(0))).isEqualTo(0x726fdb47dd0e0e31L);
        assertThat(ring.hash(message(1))).isEqualTo(0x74f839c593dc67fdL);
        assertThat(ring.hash(message(8))).isEqualTo(0x93f5f5799a932462L);
        assertThat(ring.hash(message(15))).isEqualTo(0xa129ca6149be45e5L);
    }

    @Test
    void theSameKeyFindsTheSameServer() {
        HashRing a = ring(100, 4);
        HashRing b = ring(100, 4);
        for (int c = 0; c < 1_000; c++) {
            assertThat(a.find("client-" + c)).isEqualTo(b.find("client-" + c));
        }
    }

    @Test
    void aNewServerOnlyTakesClientsAndMovesNoneBetweenTheOldOnes() {
        HashRing before = ring(100, 4);
        HashRing after = ring(100, 5);
        int moved = 0;
        for (int c = 0; c < 10_000; c++) {
            String now = after.find("client-" + c);
            if (!now.equals(before.find("client-" + c))) {
                assertThat(now).isEqualTo("server-5");
                moved++;
            }
        }
        assertThat(moved).isBetween(1_000, 3_000);       // about one fifth
    }

    @Test
    void afterTheLastPointComesTheFirst() {
        HashRing ring = ring(1, 2);
        long one = ring.hash("server-1#0");
        long two = ring.hash("server-2#0");
        String first = one < two ? "server-1" : "server-2";
        String behind = IntStream.range(0, 10_000).mapToObj(c -> "client-" + c)
                .filter(c -> ring.hash(c) > Math.max(one, two))
                .findFirst().orElseThrow();
        assertThat(ring.find(behind)).isEqualTo(first);
    }

    @Test
    void aRingWithoutServersFindsNothing() {
        assertThatThrownBy(() -> ring(10, 0).find("client"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void aNewKeyHasSixteenBytesAndIsDifferentEachTime() {
        byte[] key = HashRing.newKey();
        assertThat(key).hasSize(16).isNotEqualTo(HashRing.newKey());
    }
}
