package com.net.ch10;

import java.io.ByteArrayOutputStream;
import java.net.ProtocolException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Messages made of fields: number, length, value. New fields can be added. */
public class Fields {

    static final int ID = 1, CENTS = 2, TEA = 3;             // version 1
    static final int NOTE = 4;                               // new, can be ignored
    static final int CURRENCY = 0x80 | 5;                    // new, must be known
    static final int MUST_KNOW = 0x80;

    static final Set<Integer> OLD = Set.of(ID, CENTS, TEA);
    static final Set<Integer> NEW = Set.of(ID, CENTS, TEA, NOTE, CURRENCY);

    static void main() {
        byte[] plain = write(Map.of(ID, "1001", CENTS, "320", TEA, "Assam"));
        byte[] note = write(Map.of(ID, "1002", CENTS, "320", TEA, "Assam",
                NOTE, "no sugar"));
        byte[] yen = write(Map.of(ID, "1003", CENTS, "320", TEA, "Assam",
                CURRENCY, "JPY"));
        show("old message, new reader", plain, NEW);
        show("with a note, new reader", note, NEW);
        show("with a note, old reader", note, OLD);
        show("in yen, new reader", yen, NEW);
        show("in yen, old reader", yen, OLD);
        show("cut off", Arrays.copyOf(plain, 9), NEW);
    }

    /** The fields in the order of their numbers: number, length, value. */
    static byte[] write(Map<Integer, String> fields) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new TreeMap<>(fields).forEach((number, text) -> {
            byte[] value = text.getBytes(StandardCharsets.UTF_8);
            if (value.length > 0xff) {                           // one byte for it
                throw new IllegalArgumentException(
                        "field " + number + " has " + value.length + " bytes");
            }
            out.write(number);
            out.write(value.length);
            out.writeBytes(value);
        });
        return out.toByteArray();
    }

    /** Keeps the known fields, skips the harmless unknown ones, refuses the others. */
    static Map<Integer, String> read(byte[] message, Set<Integer> known)
            throws ProtocolException {
        Map<Integer, String> fields = new TreeMap<>();
        ByteBuffer b = ByteBuffer.wrap(message);
        try {
            while (b.hasRemaining()) {
                int number = b.get() & 0xff;
                byte[] value = new byte[b.get() & 0xff];
                b.get(value);
                if (known.contains(number)) {
                    String text = StandardCharsets.UTF_8.newDecoder()
                            .decode(ByteBuffer.wrap(value)).toString();
                    if (fields.put(number, text) != null) {
                        throw new ProtocolException("field " + number + " twice");
                    }
                } else if ((number & MUST_KNOW) != 0) {
                    throw new ProtocolException("unknown field " + number);
                }                                                // else: skip it
            }
        } catch (BufferUnderflowException e) {
            throw new ProtocolException("message is cut off");
        } catch (CharacterCodingException e) {
            throw new ProtocolException("a text is not UTF-8");
        }
        return fields;
    }

    /** One line of the output: the fields, or why the message was refused. */
    static void show(String what, byte[] message, Set<Integer> known) {
        String result;
        try {
            result = read(message, known).toString();
        } catch (ProtocolException e) {
            result = "refused: " + e.getMessage();
        }
        IO.println("%-24s %s".formatted(what, result));
    }
}
