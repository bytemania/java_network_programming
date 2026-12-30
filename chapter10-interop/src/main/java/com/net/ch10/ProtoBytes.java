package com.net.ch10;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;

/** An order in the format of Protocol Buffers, written by hand. */
public class ProtoBytes {

    static final int VARINT = 0, LEN = 2;                    // two of the wire types

    static void main(String[] args) throws IOException {
        for (long n : new long[] {1, 127, 128, 320, 4_294_967_295L}) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            varint(out, n);
            IO.println("%10d  %s".formatted(n, hex(out.toByteArray())));
        }
        byte[] order = encode(new Order(1001, 320, 2, "Earl Grey"));
        IO.println("order       " + hex(order));
        // into the folder of the argument; without one, into a new temporary folder
        Path folder = args.length > 0 ? Path.of(args[0])
                : Files.createTempDirectory("proto-order");
        Path file = Files.write(folder.resolve("order.bin"), order);
        System.err.println("written to " + file);
    }

    /** The four fields, each with its key. A zero or an empty text is left out. */
    static byte[] encode(Order o) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        number(out, 1, o.id());
        number(out, 2, o.cents());
        number(out, 3, o.quantity());
        byte[] tea = o.tea().getBytes(StandardCharsets.UTF_8);
        if (tea.length > 0) {
            varint(out, 4 << 3 | LEN);
            varint(out, tea.length);
            out.writeBytes(tea);
        }
        return out.toByteArray();
    }

    /** A key and a varint. */
    static void number(ByteArrayOutputStream out, int field, long value) {
        if (value != 0) {                                    // a zero is not sent
            varint(out, field << 3 | VARINT);
            varint(out, value);
        }
    }

    /** Seven bits in each byte, the lowest first. The top bit says: more follows. */
    static void varint(ByteArrayOutputStream out, long n) {
        while (n > 127) {
            out.write((int) (n & 0x7f | 0x80));
            n >>>= 7;
        }
        out.write((int) n);
    }

    static String hex(byte[] bytes) {
        return HexFormat.ofDelimiter(" ").formatHex(bytes);
    }
}
