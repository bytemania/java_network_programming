package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.ProtocolException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VarintsTest {

    private static ByteArrayInputStream hex(String s) {
        return new ByteArrayInputStream(HexFormat.of().parseHex(s));
    }

    @Test
    void protobufEncodesTheBooksExamples() {
        assertThat(HexFormat.of().formatHex(Varints.protobuf(1))).isEqualTo("01");
        assertThat(HexFormat.of().formatHex(Varints.protobuf(150))).isEqualTo("9601");
        assertThat(HexFormat.of().formatHex(Varints.protobuf(16_384))).isEqualTo("808001");
        assertThat(HexFormat.of().formatHex(Varints.protobuf(Integer.MAX_VALUE)))
                .isEqualTo("ffffffff07");
    }

    @Test
    void protobufRoundTripsAtEveryByteBoundary() throws IOException {
        int[] values = {0, 127, 128, 16_383, 16_384, 2_097_151, 2_097_152, 268_435_455,
            268_435_456, Integer.MAX_VALUE, -1, Integer.MIN_VALUE};
        for (int v : values) {
            assertThat(Varints.readProtobuf(new ByteArrayInputStream(Varints.protobuf(v))))
                    .as("value %d", v).isEqualTo(v);
        }
    }

    @Test
    void protobufLengthsGrowWithTheValue() {
        assertThat(Varints.protobuf(127)).hasSize(1);
        assertThat(Varints.protobuf(128)).hasSize(2);
        assertThat(Varints.protobuf(16_384)).hasSize(3);
        assertThat(Varints.protobuf(-1)).hasSize(5);          // 2^32 - 1 unsigned
    }

    @Test
    void protobufDecoderRejectsLongPaddedAndTruncatedVarints() {
        assertThatThrownBy(() -> Varints.readProtobuf(hex("ffffffffffffffffffff01")))
                .isInstanceOf(ProtocolException.class)
                .hasMessage("varint longer than 5 bytes");
        assertThatThrownBy(() -> Varints.readProtobuf(hex("8000")))
                .isInstanceOf(ProtocolException.class).hasMessage("non-minimal varint");
        assertThatThrownBy(() -> Varints.readProtobuf(hex("96")))
                .isInstanceOf(EOFException.class)
                .hasMessage("end of stream inside a varint");
    }

    @Test
    void protobufDecoderRejectsValuesBeyond32Bits() {
        // five bytes whose last byte carries bits above bit 31
        assertThatThrownBy(() -> Varints.readProtobuf(hex("ffffffff7f")))
                .isInstanceOf(ProtocolException.class)
                .hasMessage("varint larger than 32 bits");
    }

    @ParameterizedTest
    @ValueSource(strings = {"c2197c5eff14e88c:151288809941952652", "9d7f3e7d:494878333",
        "7bbd:15293", "25:37", "4025:37"})
    void quicDecodesTheRfc9000Examples(String vector) throws IOException {
        String[] parts = vector.split(":");

        assertThat(Varints.readQuic(hex(parts[0]))).isEqualTo(Long.parseLong(parts[1]));
    }

    @Test
    void quicEncodesTheShortestFormAndNotTheNonMinimalOne() {
        assertThat(HexFormat.of().formatHex(Varints.quic(37))).isEqualTo("25");
        assertThat(HexFormat.of().formatHex(Varints.quic(15_293))).isEqualTo("7bbd");
        assertThat(HexFormat.of().formatHex(Varints.quic(494_878_333L))).isEqualTo("9d7f3e7d");
        assertThat(HexFormat.of().formatHex(Varints.quic(151_288_809_941_952_652L)))
                .isEqualTo("c2197c5eff14e88c");
    }

    @Test
    void quicTwoEncodingsOfOneValueDecodeToTheSameNumber() throws IOException {
        assertThat(Varints.readQuic(hex("25"))).isEqualTo(Varints.readQuic(hex("4025")));
        assertThat(hex("25").readAllBytes()).isNotEqualTo(hex("4025").readAllBytes());
    }

    @Test
    void quicRoundTripsAtEverySizeBoundary() throws IOException {
        long[] values = {0, 63, 64, 16_383, 16_384, (1L << 30) - 1, 1L << 30, Varints.QUIC_MAX};
        int[] sizes = {1, 1, 2, 2, 4, 4, 8, 8};
        for (int i = 0; i < values.length; i++) {
            byte[] e = Varints.quic(values[i]);
            assertThat(e).as("encoding of %d", values[i]).hasSize(sizes[i]);
            assertThat(Varints.readQuic(new ByteArrayInputStream(e))).isEqualTo(values[i]);
        }
    }

    @Test
    void quicRefusesValuesItCannotEncode() {
        assertThatThrownBy(() -> Varints.quic(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Varints.quic(1L << 62))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void quicDecoderReportsTruncation() {
        assertThatThrownBy(() -> Varints.readQuic(hex("")))
                .isInstanceOf(EOFException.class).hasMessage("end of stream");
        assertThatThrownBy(() -> Varints.readQuic(hex("9d7f")))
                .isInstanceOf(EOFException.class).hasMessage("end of stream inside an integer");
    }

    @Test
    void runPrintsTheBooksOutput() throws IOException {
        List<String> log = new ArrayList<>();

        Varints.run(log::add);

        assertThat(log).hasSize(1 + 4 + 3 + 1 + 5);
        assertThat(log.get(2)).isEqualTo("            150 -> 9601         -> 150");
        assertThat(log.get(5)).isEqualTo(
                "  ffffffffffffffffffff01   java.net.ProtocolException: varint longer than 5 bytes");
        assertThat(log.getLast()).isEqualTo(
                "  4025             ->                      37 (matches), re-encoded 25");
        assertThat(log).noneMatch(l -> l.contains("WRONG"));
    }
}
