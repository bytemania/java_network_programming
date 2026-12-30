package com.net.ch10;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.ProtocolException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/** An order as bytes, exactly as in the specification. */
record Order(long id, long cents, int quantity, String tea) {

    static final int VERSION = 1;
    static final int HEAD = 12;                       // the body without the name
    static final long U32 = 0xffff_ffffL;

    /** The length in front, then the body. */
    byte[] toBytes() {
        byte[] name = tea.getBytes(StandardCharsets.UTF_8);
        if (id < 0 || id > U32 || cents < 0 || cents > U32
                || quantity < 0 || quantity > 0xffff || name.length > 0xff) {
            throw new IllegalArgumentException("does not fit: " + this);
        }
        return ByteBuffer.allocate(2 + HEAD + name.length)
                .putShort((short) (HEAD + name.length))
                .put((byte) VERSION)
                .putInt((int) id)
                .putInt((int) cents)
                .putShort((short) quantity)
                .put((byte) name.length)
                .put(name).array();
    }

    /** Reads one order, and refuses everything that the specification does not allow. */
    static Order read(DataInputStream in) throws IOException {
        int length = in.readUnsignedShort();
        if (length < HEAD || length > HEAD + 0xff) {
            throw new ProtocolException("length " + length);
        }
        byte[] body = in.readNBytes(length);
        if (body.length < length) {
            throw new EOFException("half an order");
        }
        ByteBuffer b = ByteBuffer.wrap(body);
        int version = b.get() & 0xff;
        if (version != VERSION) {
            throw new ProtocolException("version " + version);
        }
        long id = Integer.toUnsignedLong(b.getInt());
        long cents = Integer.toUnsignedLong(b.getInt());
        int quantity = Short.toUnsignedInt(b.getShort());
        if ((b.get() & 0xff) != b.remaining()) {
            throw new ProtocolException("length of the name");
        }
        String tea = StandardCharsets.UTF_8.newDecoder().decode(b).toString();
        return new Order(id, cents, quantity, tea);
    }
}
