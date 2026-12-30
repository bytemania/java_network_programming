package com.net.ch10;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.Locale;

/** Texts that look the same, and methods that depend on the country. */
public class SameText {

    static void main() {
        String one = "caf\u00e9";                          // e with accent, one sign
        String two = "cafe\u0301";                         // e, then an accent
        for (String s : new String[] {one, two}) {
            IO.println(HexFormat.ofDelimiter(" ")
                    .formatHex(s.getBytes(StandardCharsets.UTF_8)));
        }
        IO.println("equals:            " + one.equals(two));
        IO.println("equals after NFC:  " + one.equals(
                Normalizer.normalize(two, Normalizer.Form.NFC)));

        Locale turkey = Locale.of("tr", "TR");
        for (Locale l : new Locale[] {Locale.US, Locale.GERMANY, turkey}) {
            Locale.setDefault(l);
            IO.println("%s  price %s  command %s".formatted(l,
                    String.format("%.2f", 3.2),
                    WrongCharset.ascii("QUIT".toLowerCase())));
        }
        IO.println("fixed: price " + String.format(Locale.ROOT, "%.2f", 3.2)
                + "  command " + "QUIT".toLowerCase(Locale.ROOT));
    }
}
