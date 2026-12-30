package com.net.ch10;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

/** What happens when the reader uses another charset than the writer. */
public class WrongCharset {

    static void main() {
        String text = "th\u00e9 \u8336";                      // the, tea in Chinese
        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        byte[] latin1 = text.getBytes(StandardCharsets.ISO_8859_1);

        show("the text", text);
        show("UTF-8 read as UTF-8", new String(utf8, StandardCharsets.UTF_8));
        String wrong = new String(utf8, Charset.forName("windows-1252"));
        show("UTF-8 read as windows-1252", wrong);
        IO.println("... and sent on as UTF-8:    " + utf8.length
                + " bytes became " + wrong.getBytes(StandardCharsets.UTF_8).length);
        show("written as Latin-1", new String(latin1, StandardCharsets.ISO_8859_1));
        show("Latin-1 read as UTF-8", new String(latin1, StandardCharsets.UTF_8));

        try {
            StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(latin1));
        } catch (CharacterCodingException e) {
            IO.println("strict decoder:  " + e);
        }
    }

    /** One labelled line of the output. */
    static void show(String what, String text) {
        IO.println("%-28s %s".formatted(what + ":", ascii(text)));
    }

    /** Prints everything outside ASCII as a code point. */
    static String ascii(String text) {
        return text.codePoints()
                .mapToObj(c -> c < 127 ? Character.toString(c)
                        : "<%04X>".formatted(c))
                .collect(Collectors.joining());
    }
}
