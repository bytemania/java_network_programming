package com.net.ch6;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.ProtocolException;
import java.nio.ByteBuffer;
import java.util.HexFormat;

/** One message: a 4-byte length, a 4-byte request number, a type and a payload. */
record Frame(int id, byte type, byte[] payload) {

    static final byte OK = 0, BUSY = 1, FAILED = 2, CHALLENGE = 3;     // server
    static final byte LOGIN = 10, PING = 11, ECHO = 12, WAIT = 13, WHOAMI = 14;
    static final int MAX_PAYLOAD = 16 * 1024;
    static final int MAX_SIZE = 4 + 5 + MAX_PAYLOAD;

    ByteBuffer encode() {
        return ByteBuffer.allocate(9 + payload.length).putInt(5 + payload.length)
                .putInt(id).put(type).put(payload).flip();
    }

    /** Takes one frame out of the buffer; null if it is not complete yet. */
    static Frame decode(ByteBuffer in) throws ProtocolException {
        if (in.remaining() < 4) {
            return null;
        }
        int length = checked(in.getInt(in.position()));
        if (in.remaining() < 4 + length) {
            return null;
        }
        in.getInt();
        return body(in, length);
    }

    /** Waits for one frame; null if the stream ends before its first byte. */
    static Frame read(InputStream in) throws IOException {
        byte[] head = in.readNBytes(4);
        if (head.length == 0) {
            return null;
        }
        if (head.length < 4) {
            throw new EOFException("half a frame");
        }
        int length = checked(ByteBuffer.wrap(head).getInt());
        byte[] rest = in.readNBytes(length);
        if (rest.length < length) {
            throw new EOFException("half a frame");
        }
        return body(ByteBuffer.wrap(rest), length);
    }

    private static Frame body(ByteBuffer in, int length) {
        int id = in.getInt();
        byte type = in.get();
        byte[] payload = new byte[length - 5];
        in.get(payload);
        return new Frame(id, type, payload);
    }

    private static int checked(int length) throws ProtocolException {
        if (length < 5 || length > 5 + MAX_PAYLOAD) {
            throw new ProtocolException("frame length " + length);
        }
        return length;
    }

    /** Prints the two frames of Figure 6.1: WAIT for 50 ms, and its answer OK. */
    static void main() {
        byte[] fifty = ByteBuffer.allocate(4).putInt(50).array();
        HexFormat hex = HexFormat.ofDelimiter(" ");
        IO.println("request: " + hex.formatHex(new Frame(1, WAIT, fifty).encode().array()));
        IO.println("answer:  " + hex.formatHex(new Frame(1, OK, fifty).encode().array()));
    }
}
