package com.net.ch10;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.zip.DeflaterOutputStream;
import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1Integer;
import org.bouncycastle.asn1.DERSequence;
import org.bouncycastle.asn1.DERUTF8String;

/** The same orders in five formats: how many bytes? */
public class Sizes {

    record JavaOrder(long id, long cents, int quantity, String tea)
            implements Serializable { }

    static final String[] TEAS = {"tea", "Earl Grey", "th\u00e9 vert", "Assam"};

    static void main() throws IOException {
        for (int count : new int[] {1, 1000}) {
            Random random = new Random(1);
            ByteArrayOutputStream json = new ByteArrayOutputStream();
            ByteArrayOutputStream binary = new ByteArrayOutputStream();
            ByteArrayOutputStream proto = new ByteArrayOutputStream();
            ByteArrayOutputStream der = new ByteArrayOutputStream();
            ByteArrayOutputStream java = new ByteArrayOutputStream();
            ObjectOutputStream objects = new ObjectOutputStream(java);
            for (int i = 0; i < count; i++) {
                Order o = new Order(1001 + i, 320 + random.nextInt(500),
                        1 + random.nextInt(9), TEAS[(i + 1) % TEAS.length]);
                json.write(json(o).getBytes(StandardCharsets.UTF_8));
                binary.write(o.toBytes());
                byte[] message = ProtoBytes.encode(o);
                proto.write(message.length);            // it does not know its length
                proto.write(message);
                der.write(der(o));
                objects.writeObject(new JavaOrder(
                        o.id(), o.cents(), o.quantity(), o.tea()));
            }
            objects.flush();
            IO.println(count + " order(s), plain and deflated");
            print("binary", binary);
            print("Protobuf", proto);
            print("DER", der);
            print("JSON", json);
            print("Java objects", java);
        }
    }

    static String json(Order o) {
        return "{\"id\":" + o.id() + ",\"cents\":" + o.cents() + ",\"quantity\":"
                + o.quantity() + ",\"tea\":\"" + o.tea() + "\"}\n";
    }

    static byte[] der(Order o) throws IOException {
        return new DERSequence(new ASN1Encodable[] {
            new ASN1Integer(o.id()), new ASN1Integer(o.cents()),
            new ASN1Integer(o.quantity()), new DERUTF8String(o.tea())}).getEncoded();
    }

    static void print(String name, ByteArrayOutputStream bytes) throws IOException {
        ByteArrayOutputStream small = new ByteArrayOutputStream();
        try (DeflaterOutputStream out = new DeflaterOutputStream(small)) {
            bytes.writeTo(out);
        }
        IO.println("  %-13s %6d %6d".formatted(name, bytes.size(), small.size()));
    }
}
