package com.net.ch12;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** The same trade again and again, with a different attack each time. */
public class ChannelAttacks {

    // Frames to the server: 1 hello, 2 name, 3 signature, 4 5 6 orders, 7 the end
    static void main() throws Exception {
        Identity shop = Identity.create("shop", "Ed25519");
        Identity anna = Identity.create("anna", "Ed25519");
        Identity mallory = Identity.create("shop", "Ed25519");
        List<byte[]> recorded = new ArrayList<>();

        run("nothing", shop, shop, anna, (up, n, f) -> {
            if (up) {
                recorded.add(f);
            }
            return List.of(f);
        });
        run("change a bit", shop, shop, anna, (up, n, f) -> {
            f[7] ^= (byte) (up && n == 5 ? 1 : 0);
            return List.of(f);
        });
        run("send it twice", shop, shop, anna,
                (up, n, f) -> up && n == 5 ? List.of(f, f) : List.of(f));
        run("leave one out", shop, shop, anna,
                (up, n, f) -> up && n == 5 ? List.of() : List.of(f));
        run("cut the end off", shop, shop, anna,
                (up, n, f) -> up && n == 7 ? null : List.of(f));
        run("weaker exchange", shop, shop, anna,
                (up, n, f) -> List.of(up && n == 1 ? withoutHybrid(f) : f));
        run("a false shop", mallory, shop, anna, (up, n, f) -> List.of(f));
        replay(shop, anna, recorded);
    }

    /** The server has one identity. Anna expects the other one. */
    static void run(String attack, Identity server, Identity expected, Identity anna,
            Attacker.Rule rule) throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50,
                InetAddress.getLoopbackAddress());
                Attacker attacker = new Attacker(listener.getLocalPort(), rule)) {
            CompletableFuture<String> sold = CompletableFuture.supplyAsync(
                    () -> Trade.sell(listener, server, anna.keys().getPublic()));
            String bought = Trade.buy(attacker.listener.getLocalPort(), anna,
                    expected.keys().getPublic());
            IO.println("%-16s shop: %-30s anna: %s".formatted(attack, sold.get(),
                    bought));
        }
    }

    /** Sends a complete old session to the shop again. */
    static void replay(Identity shop, Identity anna, List<byte[]> recorded)
            throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50,
                InetAddress.getLoopbackAddress())) {
            CompletableFuture<String> sold = CompletableFuture.supplyAsync(
                    () -> Trade.sell(listener, shop, anna.keys().getPublic()));
            try (Socket s = new Socket(listener.getInetAddress(),
                    listener.getLocalPort())) {
                for (byte[] frame : recorded) {
                    s.getOutputStream().write(frame);
                }
                IO.println("%-16s shop: %s".formatted("an old session", sold.get()));
            }
        }
    }

    /** The downgrade attack: the hello again, without the stronger offer. */
    static byte[] withoutHybrid(byte[] hello) {
        try {
            Map<String, byte[]> parts = Hello.parse(hello).parts();
            return new Hello(Map.of("x25519", parts.get("x25519"))).toFrame();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
