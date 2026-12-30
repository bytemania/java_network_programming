package com.net.ch10;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** A new field in the middle, and an old reader that does not know it. */
public class SilentChange {

    static void main() throws IOException {
        ByteArrayOutputStream wire = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(wire);
        writeNew(out, 1001, 320, 3, "tea");
        writeNew(out, 1002, 410, 1, "Assam");

        DataInputStream in = new DataInputStream(
                new ByteArrayInputStream(wire.toByteArray()));
        try {
            while (in.available() > 0) {
                IO.println("old reader: " + readOld(in));
            }
        } catch (IOException e) {
            IO.println("old reader: " + e);
        }
    }

    /** The new version has one more byte, the priority, before the name. */
    static void writeNew(DataOutputStream out, int id, int cents, int priority,
            String tea) throws IOException {
        byte[] name = tea.getBytes(StandardCharsets.UTF_8);
        out.writeInt(id);
        out.writeInt(cents);
        out.writeByte(priority);
        out.writeByte(name.length);
        out.write(name);
    }

    /** The reader of the first version: it knows nothing about a priority. */
    static String readOld(DataInputStream in) throws IOException {
        int id = in.readInt();
        int cents = in.readInt();
        byte[] name = in.readNBytes(in.readUnsignedByte());
        return "id " + id + ", cents " + cents + ", tea \""
                + WrongCharset.ascii(new String(name, StandardCharsets.UTF_8))
                        .replaceAll("\\p{Cntrl}", "?") + "\"";
    }
}
