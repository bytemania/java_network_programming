package com.net.ch12;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ProtocolException;
import java.util.LinkedHashMap;
import java.util.Map;

/** The first message of each side: names of key exchanges, and their bytes. */
record Hello(Map<String, byte[]> parts) {

    static final int VERSION = 1;

    /** Version, number of parts, then each name and its bytes, as one frame. */
    byte[] toFrame() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeByte(VERSION);
        out.writeByte(parts.size());
        for (Map.Entry<String, byte[]> part : parts.entrySet()) {
            out.writeUTF(part.getKey());
            out.writeShort(part.getValue().length);
            out.write(part.getValue());
        }
        return Frames.wrap(bytes.toByteArray());
    }

    /** Reads a whole frame, with its length, and keeps the order of the names. */
    static Hello parse(byte[] frame) throws IOException {
        DataInputStream in = new DataInputStream(
                new ByteArrayInputStream(frame, 4, frame.length - 4));
        if (in.readUnsignedByte() != VERSION) {
            throw new ProtocolException("unknown version");
        }
        Map<String, byte[]> parts = new LinkedHashMap<>();
        for (int left = in.readUnsignedByte(); left > 0; left--) {
            String name = in.readUTF();
            byte[] value = new byte[in.readUnsignedShort()];
            in.readFully(value);
            parts.put(name, value);
        }
        return new Hello(parts);
    }
}
