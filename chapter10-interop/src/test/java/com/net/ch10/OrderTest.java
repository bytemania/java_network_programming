package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.ProtocolException;
import java.nio.charset.CharacterCodingException;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;

class OrderTest {

    private static final HexFormat HEX = HexFormat.ofDelimiter(" ");
    private static final String TWO_TEAS =
            "00 0f 01 00 00 03 e9 00 00 01 40 00 02 03 74 65 61";

    @Test
    void writesTheBytesOfTheBook() throws IOException {
        Order tea = new Order(1001, 320, 2, "tea");
        Order large = new Order(4_294_967_096L, 410, 3, "th\u00e9 vert");

        assertThat(HEX.formatHex(tea.toBytes())).isEqualTo(TWO_TEAS);
        assertThat(HEX.formatHex(large.toBytes())).isEqualTo(
                "00 15 01 ff ff ff 38 00 00 01 9a 00 03 09 74 68 c3 a9 20 76 65 72 74");
        assertThat(read(large.toBytes())).isEqualTo(large);      // not negative
    }

    @Test
    void theLargestValuesSurvive() throws IOException {
        Order largest = new Order(Order.U32, Order.U32, 0xffff, "x".repeat(255));
        Order smallest = new Order(0, 0, 0, "");

        assertThat(largest.toBytes()).hasSize(2 + 267);
        assertThat(read(largest.toBytes())).isEqualTo(largest);
        assertThat(read(smallest.toBytes())).isEqualTo(smallest);
    }

    @Test
    void refusesToWriteWhatDoesNotFit() {
        Order[] tooMuch = {
            new Order(-1, 0, 0, ""), new Order(Order.U32 + 1, 0, 0, ""),
            new Order(0, Order.U32 + 1, 0, ""), new Order(0, 0, 0x1_0000, ""),
            new Order(0, 0, 0, "\u00e9".repeat(128))         // 256 bytes, 128 signs
        };
        for (Order order : tooMuch) {
            assertThatThrownBy(order::toBytes).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void refusesWhatTheSpecificationDoesNotAllow() {
        assertRefused("00 0b", "length 11");
        assertRefused("01 0c", "length 268");
        assertRefused(TWO_TEAS.replaceFirst("0f 01", "0f 02"), "version 2");
        // The length of the name says 2, but 3 bytes follow
        assertRefused(TWO_TEAS.replace("03 74", "02 74"), "length of the name");
    }

    @Test
    void refusesHalfAnOrderAndWrongUtf8() {
        assertThatThrownBy(() -> read(HEX.parseHex(TWO_TEAS.substring(0, 20))))
                .isInstanceOf(EOFException.class);
        assertThatThrownBy(() -> read(HEX.parseHex(TWO_TEAS.replace("74 65 61", "74 65 e9"))))
                .isInstanceOf(CharacterCodingException.class);
    }

    private static void assertRefused(String bytes, String why) {
        assertThatThrownBy(() -> read(HEX.parseHex(bytes)))
                .isInstanceOf(ProtocolException.class).hasMessage(why);
    }

    private static Order read(byte[] bytes) throws IOException {
        return Order.read(new DataInputStream(new ByteArrayInputStream(bytes)));
    }
}
