package com.net.ch12;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.ProtocolException;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.util.Arrays;

/** A socket whose messages are encrypted and checked. For one thread per side. */
final class Channel implements AutoCloseable {

    static final int MAX = 16 * 1024;
    private static final byte DATA = 1, END = 2;

    private final Socket socket;
    private final DataInputStream in;
    private final FrameCipher sender, receiver;

    Channel(Socket socket, DataInputStream in, FrameCipher sender,
            FrameCipher receiver) {
        this.socket = socket;
        this.in = in;
        this.sender = sender;
        this.receiver = receiver;
    }

    /** Sends one message of at most {@link #MAX} bytes. */
    void send(byte[] data) throws IOException, GeneralSecurityException {
        if (data.length > MAX) {
            throw new IllegalArgumentException("too long for one frame");
        }
        write(DATA, data);
    }

    /** Says "that was all". Without it, the other side reports a cut connection. */
    void end() throws IOException, GeneralSecurityException {
        write(END, new byte[0]);
    }

    /** Returns null after the end. EOFException: somebody cut the connection. */
    byte[] receive() throws IOException, GeneralSecurityException {
        byte[] plain = receiver.open(Frames.read(in));
        if (plain.length > 0 && plain[0] == DATA) {
            return Arrays.copyOfRange(plain, 1, plain.length);
        } else if (plain.length == 1 && plain[0] == END) {
            return null;
        }
        throw new ProtocolException("unknown type of frame");
    }

    /** The type goes in front of the data, inside the encryption. */
    private void write(byte type, byte[] data)
            throws IOException, GeneralSecurityException {
        byte[] plain = new byte[1 + data.length];
        plain[0] = type;
        System.arraycopy(data, 0, plain, 1, data.length);
        socket.getOutputStream().write(sender.seal(plain));
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
