package com.net.ch10;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/** writeUTF does not write UTF-8. */
public class ModifiedUtf8 {

    static final HexFormat HEX = HexFormat.ofDelimiter(" ");

    static void main() throws IOException {
        String[] texts = {"tea", "a\0b", "\ud83c\udf75"};
        for (String t : texts) {
            IO.println(WrongCharset.ascii(t).replace("\0", "<0000>"));
            IO.println("  UTF-8     "
                    + HEX.formatHex(t.getBytes(StandardCharsets.UTF_8)));
            IO.println("  writeUTF  " + HEX.formatHex(writeUtf(t)));
        }
        try {
            writeUtf("x".repeat(65_536));
        } catch (IOException e) {
            IO.println("65536 letters: " + e.getMessage());
        }
    }

    /** The bytes that writeUTF sends: the length, then the text. */
    static byte[] writeUtf(String text) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new DataOutputStream(bytes).writeUTF(text);
        return bytes.toByteArray();
    }
}
