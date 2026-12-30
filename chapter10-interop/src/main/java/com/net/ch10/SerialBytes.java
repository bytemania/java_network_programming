package com.net.ch10;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.HexFormat;

/** What Java writes for an object with two fields. */
public class SerialBytes {

    static class Tea implements Serializable {

        private static final long serialVersionUID = 1;
        int cents = 320;
        String name = "Assam";
    }

    static void main() throws Exception {
        byte[] bytes = write(new Tea());
        IO.println(bytes.length + " bytes");
        for (int i = 0; i < bytes.length; i += 16) {
            int end = Math.min(i + 16, bytes.length);
            StringBuilder text = new StringBuilder();
            for (int k = i; k < end; k++) {
                char c = (char) bytes[k];
                text.append(c >= ' ' && c < 127 ? c : '.');
            }
            IO.println("%3d  %-47s  %s".formatted(i, HexFormat.ofDelimiter(" ")
                    .formatHex(bytes, i, end), text));
        }

        bytes[43] = 2;                            // as if the class had version 2
        try {
            new ObjectInputStream(new ByteArrayInputStream(bytes)).readObject();
        } catch (IOException e) {
            IO.println(e.toString().replace(": ", ":\n  ")
                    .replace(", ", ",\n  "));
        }
    }

    /** The object as Java serialization writes it. */
    static byte[] write(Object o) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(o);
        }
        return bytes.toByteArray();
    }
}
