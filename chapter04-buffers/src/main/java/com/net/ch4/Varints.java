package com.net.ch4;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.ProtocolException;
import java.util.HexFormat;
import java.util.function.Consumer;

/** Protocol Buffers varints and QUIC variable-length integers, by hand. */
public class Varints {

    static final HexFormat HEX = HexFormat.of();

    /** The largest value a QUIC variable-length integer can hold: 2^62 - 1. */
    static final long QUIC_MAX = (1L << 62) - 1;

    static void main() throws IOException {
        run(IO::println);
    }

    static void run(Consumer<String> log) throws IOException {
        log.accept("Protocol Buffers varint (7 bits per byte, low first)");
        for (int v : new int[] {1, 150, 16_384, Integer.MAX_VALUE}) {
            byte[] e = protobuf(v);
            log.accept("  %,13d -> %-12s -> %,d".formatted(v, HEX.formatHex(e),
                    readProtobuf(new ByteArrayInputStream(e))));
        }
        for (String bad : new String[] {"ffffffffffffffffffff01", "8000", "96"}) {
            try {
                readProtobuf(new ByteArrayInputStream(HEX.parseHex(bad)));
            } catch (IOException e) {
                log.accept("  %-24s %s".formatted(bad, e));
            }
        }

        log.accept("QUIC variable-length integer (RFC 9000, Appendix A.1)");
        String[][] vectors = {
            {"c2197c5eff14e88c", "151288809941952652"}, {"9d7f3e7d", "494878333"},
            {"7bbd", "15293"}, {"25", "37"}, {"4025", "37"}};
        for (String[] t : vectors) {
            long v = readQuic(new ByteArrayInputStream(HEX.parseHex(t[0])));
            log.accept("  %-16s -> %,23d %s, re-encoded %s".formatted(t[0], v,
                    Long.toString(v).equals(t[1]) ? "(matches)" : "(WRONG)",
                    HEX.formatHex(quic(v))));
        }
    }

    static byte[] protobuf(int value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        long v = Integer.toUnsignedLong(value);
        while (v >= 0x80) {
            out.write((int) (v & 0x7f) | 0x80);           // more bytes follow
            v >>>= 7;
        }
        out.write((int) v);
        return out.toByteArray();
    }

    /** A 32-bit varint: at most 5 bytes, no padding, no bits beyond 32. */
    static int readProtobuf(InputStream in) throws IOException {
        long value = 0;
        for (int i = 0; i < 5; i++) {
            int b = in.read();
            if (b < 0) {
                throw new EOFException("end of stream inside a varint");
            }
            value |= (long) (b & 0x7f) << (7 * i);
            if ((b & 0x80) == 0) {
                if (b == 0 && i > 0) {
                    throw new ProtocolException("non-minimal varint");
                }
                if (value >>> 32 != 0) {
                    throw new ProtocolException("varint larger than 32 bits");
                }
                return (int) value;
            }
        }
        throw new ProtocolException("varint longer than 5 bytes");
    }

    /** The shortest QUIC encoding of a value from 0 to 2^62 - 1. */
    static byte[] quic(long v) {
        if (v < 0 || v > QUIC_MAX) {
            throw new IllegalArgumentException("outside 0..2^62-1: " + v);
        }
        int length = v < 1L << 6 ? 1 : v < 1L << 14 ? 2 : v < 1L << 30 ? 4 : 8;
        byte[] out = new byte[length];
        for (int i = length - 1; i >= 0; i--, v >>>= 8) {
            out[i] = (byte) v;
        }
        out[0] |= (byte) (Integer.numberOfTrailingZeros(length) << 6);
        return out;
    }

    /** Figure 45 of RFC 9000: the two top bits give the length. */
    static long readQuic(InputStream in) throws IOException {
        int first = in.read();
        if (first < 0) {
            throw new EOFException("end of stream");
        }
        int length = 1 << (first >> 6);
        long v = first & 0x3f;
        for (int i = 1; i < length; i++) {
            int b = in.read();
            if (b < 0) {
                throw new EOFException("end of stream inside an integer");
            }
            v = (v << 8) | b;
        }
        return v;
    }
}
