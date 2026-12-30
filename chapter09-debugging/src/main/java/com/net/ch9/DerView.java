package com.net.ch9;

import java.io.IOException;
import java.util.Date;
import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1Integer;
import org.bouncycastle.asn1.ASN1Primitive;
import org.bouncycastle.asn1.DERGeneralizedTime;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.DERSequence;
import org.bouncycastle.asn1.DERUTF8String;
import org.bouncycastle.asn1.util.ASN1Dump;

/** The same message as raw bytes, and with its structure. */
public class DerView {

    static void main() throws IOException {
        DERSequence order = new DERSequence(new ASN1Encodable[] {
            new ASN1Integer(17),
            new DERUTF8String("tea"),
            new DERSequence(new ASN1Encodable[] {
                new ASN1Integer(250), new DERGeneralizedTime(new Date(0))}),
            new DEROctetString(new byte[] {1, 2, 3, 4})
        });
        byte[] onTheWire = order.getEncoded();
        IO.println(HexDump.of(onTheWire, onTheWire.length));
        IO.println(ASN1Dump.dumpAsString(
                ASN1Primitive.fromByteArray(onTheWire), true));
    }
}
