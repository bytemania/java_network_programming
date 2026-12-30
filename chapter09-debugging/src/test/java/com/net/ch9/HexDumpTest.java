package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class HexDumpTest {

    @Test
    void showsPositionNumbersAndText() {
        byte[] data = "\0\fprice of tea".getBytes(StandardCharsets.US_ASCII);

        assertThat(HexDump.of(data, data.length)).isEqualTo(
                "  0000  00 0c 70 72 69 63 65 20 6f 66 20 74 65 61        ..price of tea\n");
    }

    @Test
    void startsANewLineAfterSixteenBytes() {
        byte[] data = "abcdefghijklmnopq".getBytes(StandardCharsets.US_ASCII);

        assertThat(HexDump.of(data, data.length).lines()).containsExactly(
                "  0000  61 62 63 64 65 66 67 68 69 6a 6b 6c 6d 6e 6f 70  abcdefghijklmnop",
                "  0010  71" + " ".repeat(47) + "q");
    }

    @Test
    void bytesThatAreNotPrintableBecomeDots() {
        byte[] data = {0x1f, 0x20, 0x7e, 0x7f, (byte) 0x80, (byte) 0xff};

        assertThat(HexDump.of(data, data.length)).endsWith("  . ~...\n");
    }

    @Test
    void printsOnlyTheGivenLength() {
        byte[] buffer = {'a', 'b', 'c'};

        assertThat(HexDump.of(buffer, 2)).endsWith("  ab\n").doesNotContain("63");
        assertThat(HexDump.of(buffer, 0)).isEmpty();
        assertThatThrownBy(() -> HexDump.of(buffer, 4))
                .isInstanceOf(IndexOutOfBoundsException.class);
    }
}
