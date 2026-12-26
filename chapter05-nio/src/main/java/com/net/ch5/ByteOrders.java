package com.net.ch5;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Consumer;
import org.bouncycastle.util.Pack;

/** The same number in both byte orders, and what happens when peers disagree. */
public class ByteOrders {

    static final HexFormat HEX = HexFormat.ofDelimiter(" ");

    /** An int, a short and a long laid out in one byte order. */
    record Layout(ByteOrder order, String intHex, String shortHex, String longHex) { }

    /** A little-endian length that crossed the wire, read both ways. */
    record Disagreement(int sent, String wire, int readAsBig, int readAsLittle) { }

    /** The value 5 read through the buffer and through buffers derived from it. */
    record Derived(int buffer, int duplicate, int slice, int readOnly, int intView) { }

    /** Conversions that do not use a ByteBuffer. */
    record Other(String packLittle, int reversed, String utf8) { }

    record Findings(ByteOrder nativeOrder, List<Layout> layouts,
            List<Disagreement> disagreements, Derived derived, Other other) { }

    static void main() throws Exception {
        run(IO::println);
    }

    static Findings run(Consumer<String> log) throws Exception {
        log.accept("this processor: " + ByteOrder.nativeOrder());
        List<Layout> layouts = new ArrayList<>();
        for (ByteOrder order : new ByteOrder[] {
                ByteOrder.BIG_ENDIAN, ByteOrder.LITTLE_ENDIAN}) {
            layouts.add(layout(order));
            Layout l = layouts.getLast();
            log.accept("%-13s  int %s | short %s | long %s".formatted(order,
                    l.intHex(), l.shortHex(), l.longHex()));
        }

        log.accept("-- the sender writes little-endian lengths");
        List<Disagreement> disagreements = new ArrayList<>();
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
                SocketChannel out = SocketChannel.open(listener.getLocalAddress());
                SocketChannel in = listener.accept()) {
            for (int length : new int[] {5, 200, 0x01000001}) {
                Disagreement d = send(out, in, length);
                disagreements.add(d);
                log.accept(("sent %d, wire %s, read as big %d, "
                        + "as little %d").formatted(d.sent(), d.wire(),
                        d.readAsBig(), d.readAsLittle()));
            }
        }

        log.accept("-- the order belongs to the buffer object");
        Derived derived = derived();
        log.accept("buffer:           " + derived.buffer());
        log.accept("duplicate():      " + derived.duplicate());
        log.accept("slice():          " + derived.slice());
        log.accept("asReadOnlyBuffer: " + derived.readOnly());
        log.accept("asIntBuffer():    " + derived.intView());

        log.accept("-- without a ByteBuffer");
        Other other = other();
        log.accept("BC Pack, little:  " + other.packLittle());
        log.accept("reverseBytes(5):  " + other.reversed());
        log.accept("UTF-8 \"hello\":    " + other.utf8());
        return new Findings(ByteOrder.nativeOrder(), layouts, disagreements, derived, other);
    }

    static Layout layout(ByteOrder order) {
        ByteBuffer b = ByteBuffer.allocate(14).order(order);
        b.putInt(0x0A0B0C0D).putShort((short) 443).putLong(1);
        return new Layout(order, HEX.formatHex(b.array(), 0, 4),
                HEX.formatHex(b.array(), 4, 6), HEX.formatHex(b.array(), 6, 14));
    }

    /** Sends a little-endian length, and reads it back as the other side would. */
    static Disagreement send(SocketChannel out, SocketChannel in, int length)
            throws IOException {
        out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(length).flip());
        ByteBuffer header = ByteBuffer.allocate(4);
        while (header.hasRemaining() && in.read(header) >= 0) { }
        String wire = HEX.formatHex(header.array());
        int asBig = header.getInt(0);                 // a new buffer is big-endian
        int asLittle = header.order(ByteOrder.LITTLE_ENDIAN).getInt(0);
        return new Disagreement(length, wire, asBig, asLittle);
    }

    static Derived derived() {
        ByteBuffer little = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        little.putInt(0, 5);
        return new Derived(little.getInt(0), little.duplicate().getInt(0),
                little.slice().getInt(0), little.asReadOnlyBuffer().getInt(0),
                little.asIntBuffer().get(0));
    }

    static Other other() {
        return new Other(HEX.formatHex(Pack.intToLittleEndian(0x0A0B0C0D)),
                Integer.reverseBytes(5),
                HEX.formatHex("hello".getBytes(StandardCharsets.UTF_8)));
    }
}
