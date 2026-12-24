package com.net.ch4;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ProtocolException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Consumer;
import org.bouncycastle.util.Pack;

/** Frames with a 4-byte big-endian length, and what a lying length does. */
public class LengthFraming {

    static final int MAX_FRAME = 1 << 20;                 // 1 MiB

    /** The four header-plus-payload inputs of the attacks, as hex. */
    static final String[] ATTACKS = {"ffffffff", "7fffffff", "40000000", "00100001",
                                     "00000064" + "00".repeat(40)};

    /** Run with -Xmx256m, as in the book, so that a 1 GiB request cannot succeed. */
    static void main() throws Exception {
        sendFrames(new int[] {5, 0, 70_000}, IO::println);
        attack(IO::println);
    }

    /** Sends frames of the given sizes through a loopback socket and reads them back. */
    static List<Integer> sendFrames(int[] sizes, Consumer<String> log) throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        List<Integer> received = new ArrayList<>();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback);
                Socket sender = new Socket(loopback, listener.getLocalPort());
                Socket receiver = listener.accept()) {
            OutputStream out = sender.getOutputStream();
            for (int size : sizes) {
                writeFrame(out, new byte[size]);
            }
            sender.shutdownOutput();
            InputStream in = receiver.getInputStream();
            for (byte[] f; (f = readFrame(in)) != null; ) {
                received.add(f.length);
                log.accept("frame of " + f.length + " bytes");
            }
            log.accept("end of stream between frames: clean close");
        }
        return received;
    }

    /** Feeds the five hostile inputs to the naive and the checked decoder. */
    static void attack(Consumer<String> log) {
        HexFormat hex = HexFormat.of();
        for (String a : ATTACKS) {
            byte[] bytes = hex.parseHex(a);
            log.accept("");
            log.accept(a.substring(0, 8)
                    + (bytes.length > 4 ? " + " + (bytes.length - 4) + " bytes" : ""));
            log.accept("  naive:   " + naive(bytes));
            log.accept("  checked: " + checked(bytes));
        }
    }

    /** The whole frame in one array, written in one call. */
    static void writeFrame(OutputStream out, byte[] payload) throws IOException {
        if (payload.length > MAX_FRAME) {
            throw new IllegalArgumentException("payload too large");
        }
        byte[] frame = new byte[4 + payload.length];
        Pack.intToBigEndian(payload.length, frame, 0);
        System.arraycopy(payload, 0, frame, 4, payload.length);
        out.write(frame);
    }

    /** Returns null at a clean end of stream, between two frames. */
    static byte[] readFrame(InputStream in) throws IOException {
        byte[] header = in.readNBytes(4);
        if (header.length == 0) {
            return null;
        }
        if (header.length < 4) {
            throw new EOFException("end of stream inside a header");
        }
        int length = Pack.bigEndianToInt(header, 0);
        if (length < 0 || length > MAX_FRAME) {          // before any allocation
            throw new ProtocolException("frame length " + length
                    + " outside 0.." + MAX_FRAME);
        }
        byte[] payload = in.readNBytes(length);
        if (payload.length < length) {
            throw new EOFException("truncated frame: " + payload.length
                    + " of " + length + " bytes");
        }
        return payload;
    }

    static String naive(byte[] input) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(input));
            byte[] payload = new byte[in.readInt()];       // trusts the peer
            in.readFully(payload);
            return payload.length + " bytes";
        } catch (Throwable e) {                           // includes OutOfMemoryError
            return e.toString();
        }
    }

    static String checked(byte[] input) {
        try {
            return readFrame(new ByteArrayInputStream(input)).length + " bytes";
        } catch (IOException e) {
            return e.toString();
        }
    }
}
