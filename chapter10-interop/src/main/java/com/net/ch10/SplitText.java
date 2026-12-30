package com.net.ch10;

import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/** A character of several bytes that arrives in two reads. */
public class SplitText {

    static void main() throws IOException {
        byte[] wire = "th\u00e9 \u8336".getBytes(StandardCharsets.UTF_8);

        InputStream in = new ByteArrayInputStream(wire);
        StringBuilder wrong = new StringBuilder();
        for (byte[] part; (part = in.readNBytes(3)).length > 0; ) {
            wrong.append(new String(part, StandardCharsets.UTF_8));
        }
        IO.println("each part on its own: "
                + WrongCharset.ascii(wrong.toString()));

        Reader reader = new InputStreamReader(
                new SmallReads(new ByteArrayInputStream(wire)),
                StandardCharsets.UTF_8);
        StringBuilder right = new StringBuilder();
        for (int c; (c = reader.read()) >= 0; ) {
            right.append((char) c);
        }
        IO.println("one decoder for all:  "
                + WrongCharset.ascii(right.toString()));
    }

    /** Gives at most three bytes per read, like a slow network. */
    static class SmallReads extends FilterInputStream {

        SmallReads(InputStream in) {
            super(in);
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            return super.read(b, off, Math.min(len, 3));
        }
    }
}
