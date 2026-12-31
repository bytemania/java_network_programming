package com.net.ch12;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/** Both sides of a small trade. Each side says in one line how it ended. */
final class Trade {

    static final List<String> NAMES = List.of("hybrid", "x25519");

    private Trade() {
    }

    /** The shop: serves one customer, and says which orders arrived and how it ended. */
    static String sell(ServerSocket listener, Identity shop, PublicKey anna) {
        StringJoiner orders = new StringJoiner(", ");
        try (Socket s = listener.accept();
                Channel channel = Handshake.server(s, NAMES, shop,
                        Map.of("anna", anna))) {
            for (byte[] m = channel.receive(); m != null; m = channel.receive()) {
                orders.add(new String(m, StandardCharsets.UTF_8));
            }
            channel.send("thank you".getBytes(StandardCharsets.UTF_8));
            channel.end();
            return orders + ", the end";
        } catch (IOException | GeneralSecurityException e) {
            return orders.add(reason(e)).toString();
        }
    }

    /** Anna: three orders, and then the answer of the shop or the reason for none. */
    static String buy(int port, Identity anna, PublicKey shop) {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port);
                Channel channel = Handshake.client(s, NAMES, anna, shop)) {
            for (String order : new String[] {"one", "two", "three"}) {
                channel.send(order.getBytes(StandardCharsets.UTF_8));
            }
            channel.end();
            return new String(channel.receive(), StandardCharsets.UTF_8);
        } catch (IOException | GeneralSecurityException e) {
            return reason(e);
        }
    }

    /** The message of a refusal, or else the kind of the exception. */
    static String reason(Exception e) {
        return e.getClass() == GeneralSecurityException.class ? e.getMessage()
                : e.getClass().getSimpleName();
    }
}
