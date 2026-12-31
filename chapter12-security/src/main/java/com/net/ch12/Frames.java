package com.net.ch12;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.ProtocolException;
import java.nio.ByteBuffer;

/** Every message on the wire: a length (4 bytes), and then that many bytes. */
final class Frames {

    private Frames() {
    }

    /** The body with its length in front. */
    static byte[] wrap(byte[] body) {
        return ByteBuffer.allocate(4 + body.length).putInt(body.length)
                .put(body).array();
    }

    /** Returns the length and the body together, as they came. */
    static byte[] read(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length < 0 || length > FrameCipher.MAX) {
            throw new ProtocolException("a frame of " + length + " bytes");
        }
        byte[] frame = new byte[4 + length];
        ByteBuffer.wrap(frame).putInt(length);
        in.readFully(frame, 4, length);
        return frame;
    }
}
