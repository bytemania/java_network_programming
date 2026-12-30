package com.net.ch10;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/** How long is a text? It depends on what you count. */
public class TextBytes {

    static final Charset[] CHARSETS = {StandardCharsets.UTF_8,
        StandardCharsets.UTF_16BE, StandardCharsets.ISO_8859_1};

    static void main() {
        String[] texts = {"tea", "th\u00e9", "\u8336", "\ud83c\udf75"};
        String[] names = {"tea", "the (e with accent)", "tea in Chinese", "tea cup"};
        for (int i = 0; i < texts.length; i++) {
            String t = texts[i];
            IO.println("%s: length() %d, code points %d".formatted(names[i],
                    t.length(), t.codePointCount(0, t.length())));
            for (Charset c : CHARSETS) {
                byte[] bytes = t.getBytes(c);
                IO.println("  %-10s  %d bytes  %s".formatted(c, bytes.length,
                        HexFormat.ofDelimiter(" ").formatHex(bytes)));
            }
        }
    }
}
