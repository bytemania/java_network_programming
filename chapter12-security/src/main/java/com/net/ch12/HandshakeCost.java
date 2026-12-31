package com.net.ch12;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/** The same handshake three times: what do the new algorithms cost? */
public class HandshakeCost {

    static final int ROUNDS = 400;

    static void main() throws Exception {
        for (int pass = 1; pass <= 4; pass++) {          // three of them: warm-up
            boolean print = pass == 4;
            measure(print, "x25519", "Ed25519");
            measure(print, "hybrid", "Ed25519");
            measure(print, "hybrid", "ML-DSA-65");
        }
    }

    /** The bytes of one handshake and the median time of {@link #ROUNDS} of them. */
    static void measure(boolean print, String exchange, String signature)
            throws Exception {
        Identity shop = Identity.create("shop", signature);
        Identity anna = Identity.create("anna", signature);
        AtomicLong bytes = new AtomicLong();
        long[] times = new long[ROUNDS];
        try (ServerSocket listener = new ServerSocket(0, 50,
                InetAddress.getLoopbackAddress());
                Attacker tap = new Attacker(listener.getLocalPort(), (up, n, f) -> {
                    bytes.addAndGet(f.length);
                    return List.of(f);
                })) {
            Thread.ofPlatform().daemon().start(() -> serve(listener, exchange, shop,
                    anna));
            for (int i = 0; i < ROUNDS; i++) {
                // The first connection is counted, and the others are timed.
                int port = i == 0 ? tap.listener.getLocalPort()
                        : listener.getLocalPort();
                long start = System.nanoTime();
                try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port);
                        Channel channel = Handshake.client(s, List.of(exchange), anna,
                                shop.keys().getPublic())) {
                    channel.receive();                   // the server has accepted
                }
                times[i] = System.nanoTime() - start;
            }
        }
        Arrays.sort(times);
        if (print) {
            IO.println("%s with %-9s  %6d bytes  %.2f ms".formatted(exchange,
                    signature, bytes.get(), times[ROUNDS / 2] / 1e6));
        }
    }

    /** The shop: a handshake and the end, until the listener is closed. */
    static void serve(ServerSocket listener, String exchange, Identity shop,
            Identity anna) {
        while (!listener.isClosed()) {
            try (Socket s = listener.accept();
                    Channel channel = Handshake.server(s, List.of(exchange), shop,
                            Map.of("anna", anna.keys().getPublic()))) {
                channel.end();
            } catch (Exception e) {
                // the listener is closed: the measurement is over
            }
        }
    }
}
