package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.ProtocolException;
import java.util.HexFormat;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FieldsTest {

    private static final HexFormat HEX = HexFormat.ofDelimiter(" ");

    @Test
    void writesNumberLengthAndValueInTheOrderOfTheNumbers() {
        byte[] message = Fields.write(Map.of(Fields.CENTS, "320", Fields.ID, "7"));

        assertThat(HEX.formatHex(message)).isEqualTo("01 01 37 02 03 33 32 30");
    }

    @Test
    void anOldReaderSkipsAHarmlessFieldButNotOneItMustKnow() throws ProtocolException {
        byte[] note = Fields.write(Map.of(Fields.ID, "1", Fields.NOTE, "no sugar"));
        byte[] yen = Fields.write(Map.of(Fields.ID, "1", Fields.CURRENCY, "JPY"));

        assertThat(Fields.read(note, Fields.OLD)).containsExactly(Map.entry(Fields.ID, "1"));
        assertThat(Fields.read(yen, Fields.NEW)).containsEntry(Fields.CURRENCY, "JPY");
        assertThatThrownBy(() -> Fields.read(yen, Fields.OLD))
                .isInstanceOf(ProtocolException.class).hasMessage("unknown field 133");
    }

    @Test
    void refusesToWriteAValueWhoseLengthDoesNotFitInOneByte() throws ProtocolException {
        String longest = "x".repeat(255);
        byte[] message = Fields.write(Map.of(Fields.NOTE, longest));

        assertThat(Fields.read(message, Fields.NEW)).containsEntry(Fields.NOTE, longest);
        assertThatThrownBy(() -> Fields.write(Map.of(Fields.NOTE, "\u00e9".repeat(128))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("field 4 has 256 bytes");
    }

    @Test
    void refusesAFieldTwiceAndAMessageCutOff() {
        assertRefused("01 01 37 01 01 38", "field 1 twice");
        assertRefused("01", "message is cut off");               // no length
        assertRefused("01 02 37", "message is cut off");         // half a value
        assertRefused("09 05 00", "message is cut off");         // also when unknown
    }

    private static void assertRefused(String bytes, String why) {
        assertThatThrownBy(() -> Fields.read(HEX.parseHex(bytes), Fields.NEW))
                .isInstanceOf(ProtocolException.class).hasMessage(why);
    }

    @Test
    void refusesATextThatIsNotUtf8() {
        byte[] bad = {Fields.TEA, 2, (byte) 0xc3, 0x28};

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> Fields.read(bad, Fields.NEW))
                .isInstanceOf(java.net.ProtocolException.class)
                .hasMessage("a text is not UTF-8");
    }
}
