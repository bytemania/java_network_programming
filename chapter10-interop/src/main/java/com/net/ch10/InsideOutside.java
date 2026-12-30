package com.net.ch10;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/** The same tea cup, inside a String and as bytes. */
public class InsideOutside {

    static void main() {
        String cup = "\ud83c\udf75";
        IO.println("length()              " + cup.length());
        IO.println("code points           "
                + cup.codePointCount(0, cup.length()));
        IO.println("charAt(0), charAt(1)  %04x %04x".formatted(
                (int) cup.charAt(0), (int) cup.charAt(1)));

        IO.println("default charset       " + Charset.defaultCharset());
        IO.println("getBytes()            " + hex(cup.getBytes()));
        IO.println("getBytes(UTF_16BE)    "
                + hex(cup.getBytes(StandardCharsets.UTF_16BE)));

        String half = cup.substring(0, 1);                  // cuts the sign in two
        IO.println("half a cup            " + hex(half.getBytes()));
    }

    static String hex(byte[] bytes) {
        return HexFormat.ofDelimiter(" ").formatHex(bytes);
    }
}
