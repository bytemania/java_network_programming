package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UTFDataFormatException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;

class ModifiedUtf8Test {

    private static final HexFormat HEX = HexFormat.ofDelimiter(" ");

    @Test
    void aLengthComesFirstAndPlainTextLooksLikeUtf8() throws IOException {
        assertThat(written("tea")).isEqualTo("00 03 74 65 61");
        assertThat(written("")).isEqualTo("00 00");
    }

    @Test
    void theCharacterZeroAndTheTeaCupAreNotUtf8() throws IOException {
        assertThat(written("a\0b")).isEqualTo("00 04 61 c0 80 62");
        assertThat(written("\ud83c\udf75")).isEqualTo("00 06 ed a0 bc ed bd b5");

        for (String bytes : new String[] {"61 c0 80 62", "ed a0 bc ed bd b5"}) {
            var strict = StandardCharsets.UTF_8.newDecoder();
            assertThatThrownBy(() -> strict.decode(ByteBuffer.wrap(HEX.parseHex(bytes))))
                    .isInstanceOf(CharacterCodingException.class);
        }
    }

    @Test
    void aTextCanHaveAtMost65535Bytes() throws IOException {
        assertThat(ModifiedUtf8.writeUtf("x".repeat(65_535))).hasSize(65_537);
        assertThatThrownBy(() -> ModifiedUtf8.writeUtf("x".repeat(65_536)))
                .isInstanceOf(UTFDataFormatException.class);
    }

    private static String written(String text) throws IOException {
        return HEX.formatHex(ModifiedUtf8.writeUtf(text));
    }
}
