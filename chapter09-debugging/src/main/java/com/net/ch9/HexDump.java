package com.net.ch9;

import java.util.HexFormat;

/** Prints bytes as position, hexadecimal numbers and text. */
final class HexDump {

    private static final HexFormat HEX = HexFormat.ofDelimiter(" ");

    /** The first {@code length} bytes of {@code data}, 16 per line. */
    static String of(byte[] data, int length) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < length; i += 16) {
            int end = Math.min(i + 16, length);
            out.append("  %04x  %-47s  ".formatted(i, HEX.formatHex(data, i, end)));
            for (int k = i; k < end; k++) {
                boolean visible = data[k] >= 0x20 && data[k] < 0x7f;
                out.append(visible ? (char) data[k] : '.');
            }
            out.append('\n');
        }
        return out.toString();
    }
}
