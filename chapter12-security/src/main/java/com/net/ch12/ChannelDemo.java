package com.net.ch12;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.security.PublicKey;
import java.util.HexFormat;
import java.util.List;

/** Three orders through the channel, seen from the wire and from both ends. */
public class ChannelDemo {

    static void main() throws Exception {
        Identity shop = Identity.create("shop", "Ed25519");
        Identity anna = Identity.create("anna", "Ed25519");
        PublicKey annaKey = anna.keys().getPublic();
        try (ServerSocket listener = new ServerSocket(0, 50,
                InetAddress.getLoopbackAddress());
                Attacker tap = new Attacker(listener.getLocalPort(),
                        ChannelDemo::print)) {
            Thread server = Thread.ofVirtual().start(() -> IO.println(
                    "the shop got: " + Trade.sell(listener, shop, annaKey)));
            String answer = Trade.buy(tap.listener.getLocalPort(), anna,
                    shop.keys().getPublic());
            server.join();
            IO.println("anna got: " + answer);
        }
    }

    /** Prints the first 16 bytes, and changes nothing. */
    static synchronized List<byte[]> print(boolean toServer, int n, byte[] frame) {
        IO.println("%s %d  %4d bytes  %s".formatted(toServer ? "-->" : "<--", n,
                frame.length, HexFormat.ofDelimiter(" ")
                        .formatHex(frame, 0, Math.min(16, frame.length))));
        return List.of(frame);
    }
}
