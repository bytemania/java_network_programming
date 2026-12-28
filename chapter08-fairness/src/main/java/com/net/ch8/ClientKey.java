package com.net.ch8;

import java.net.InetAddress;
import java.util.HexFormat;

/** The name of a waiting line for clients that have not logged in. */
final class ClientKey {

    /** The whole IPv4 address, or the first 64 bits of an IPv6 address. */
    static String of(InetAddress address) {
        byte[] b = address.getAddress();
        return HexFormat.of().formatHex(b, 0, b.length == 4 ? 4 : 8);
    }

    static void main() {
        for (String s : new String[] {
                "192.0.2.7", "::ffff:192.0.2.7", "2001:db8:1:2::1",
                "2001:db8:1:2:5cff:fe00:12:34", "2001:db8:1:3::1"}) {
            IO.println("%-30s %s".formatted(s, of(InetAddress.ofLiteral(s))));
        }
    }
}
