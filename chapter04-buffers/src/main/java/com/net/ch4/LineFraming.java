package com.net.ch4;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.ProtocolException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Lenient and strict line framing on the same input. */
public class LineFraming {

    static final int MAX_LINE = 1_000;

    static final String[][] CASES = {
        {"CRLF only", "HELO a\r\nMAIL b\r\n"},
        {"bare CR", "HELO a\rMAIL b\r\n"},
        {"bare LF", "HELO a\nMAIL b\r\n"},
        {"100 000 bytes, no end", "A".repeat(100_000)},
    };

    static void main() throws IOException {
        for (String[] c : CASES) {
            byte[] input = c[1].getBytes(StandardCharsets.US_ASCII);
            IO.println(c[0] + ":");
            IO.println("  BufferedReader: " + lenient(input));
            IO.println("  strict reader:  " + strict(input));
        }
    }

    static String lenient(byte[] input) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(
                new ByteArrayInputStream(input), StandardCharsets.US_ASCII));
        List<String> lines = new ArrayList<>();
        for (String line; (line = r.readLine()) != null; ) {
            lines.add(line.length() > 20 ? line.length() + " chars" : line);
        }
        return lines.size() + " line(s) " + lines;
    }

    static String strict(byte[] input) {
        InputStream in = new ByteArrayInputStream(input);
        List<String> lines = new ArrayList<>();
        try {
            for (String line; (line = readLine(in)) != null; ) {
                lines.add(line);
            }
            return lines.size() + " line(s) " + lines;
        } catch (IOException e) {
            return "rejected after " + lines.size() + " line(s): " + e.getMessage();
        }
    }

    /** One line ended by CR LF; bare CR or LF, long lines and EOF are errors. */
    static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        int b = in.read();
        if (b < 0) {
            return null;                                  // clean end of stream
        }
        while (true) {
            if (b < 0) {
                throw new EOFException("end of stream inside a line");
            }
            if (b == '\n') {
                throw new ProtocolException("bare LF at byte " + line.size());
            }
            if (b == '\r') {
                if (in.read() != '\n') {
                    throw new ProtocolException("bare CR at byte " + line.size());
                }
                return line.toString(StandardCharsets.US_ASCII);
            }
            if (line.size() == MAX_LINE) {
                throw new ProtocolException("line longer than " + MAX_LINE
                        + " bytes");
            }
            line.write(b);
            b = in.read();
        }
    }
}
