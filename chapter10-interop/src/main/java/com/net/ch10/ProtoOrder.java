package com.net.ch10;

import com.google.protobuf.InvalidProtocolBufferException;
import com.net.ch10.pb.TeaOrder;
import java.util.Arrays;
import java.util.HexFormat;

/** The classes that protoc made, and what they accept. */
public class ProtoOrder {

    static void main() throws InvalidProtocolBufferException {
        TeaOrder order = TeaOrder.newBuilder()
                .setId(1001).setCents(320).setQuantity(2).setTea("Earl Grey").build();
        byte[] byHand = ProtoBytes.encode(new Order(1001, 320, 2, "Earl Grey"));
        IO.println("same bytes as by hand: "
                + Arrays.equals(order.toByteArray(), byHand));

        byte[] large = ProtoBytes.encode(new Order(1, 3_000_000_000L, 1, "tea"));
        int cents = TeaOrder.parseFrom(large).getCents();
        IO.println("3000000000 cents: " + cents + ", or "
                + Integer.toUnsignedLong(cents));

        read("cents twice", "08 e9 07 10 c0 02 10 05");
        read("field 5 is unknown", "08 e9 07 10 c0 02 2a 02 68 69");
        read("no cents", "08 e9 07");
        read("no bytes at all", "");
        read("cut off", "08 e9 07 10 c0");
    }

    /** Parses the bytes, and shows what the library makes of them. */
    static void read(String name, String hex) {
        byte[] bytes = HexFormat.ofDelimiter(" ").parseHex(hex);
        try {
            TeaOrder o = TeaOrder.parseFrom(bytes);
            IO.println("%-18s  id %d, cents %d, written again: %s".formatted(name,
                    o.getId(), o.getCents(), ProtoBytes.hex(o.toByteArray())));
        } catch (InvalidProtocolBufferException e) {
            IO.println("%-18s  refused".formatted(name));
        }
    }
}
