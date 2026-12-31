package com.net.ch12;

import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.Map;

/** 400 MB over the loopback: without protection, and through two channels. */
public class ChannelSpeed {

    static final int PIECES = 25_600;                    // of 16 KB each

    static void main() throws Exception {
        for (int i = 1; i <= 8; i++) {
            double plain = plain();
            double classic = channel("x25519", "Ed25519");
            double quantum = channel("hybrid", "ML-DSA-65");
            if (i > 5) {                                 // the others: warm-up
                IO.println(("plain %4.0f, classic %4.0f, post-quantum %4.0f"
                        + " MB/s").formatted(plain, classic, quantum));
            }
        }
    }

    /** MB per second through a socket, as the reader sees it. */
    static double plain() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50,
                InetAddress.getLoopbackAddress())) {
            Thread.ofPlatform().start(() -> {
                try (Socket s = listener.accept()) {
                    byte[] piece = new byte[Channel.MAX];
                    for (int i = 0; i < PIECES; i++) {
                        s.getOutputStream().write(piece);
                    }
                } catch (Exception e) {
                    IO.println(e);
                }
            });
            try (Socket s = new Socket(listener.getInetAddress(),
                    listener.getLocalPort())) {
                InputStream in = s.getInputStream();
                long start = System.nanoTime();
                byte[] piece = new byte[Channel.MAX];
                while (in.read(piece) > 0) { }
                return speed(start);
            }
        }
    }

    /** The same bytes through a channel with this key exchange and these signatures. */
    static double channel(String exchange, String signature) throws Exception {
        Identity shop = Identity.create("shop", signature);
        Identity anna = Identity.create("anna", signature);
        try (ServerSocket listener = new ServerSocket(0, 50,
                InetAddress.getLoopbackAddress())) {
            Thread.ofPlatform().start(() -> {
                try (Socket s = listener.accept();
                        Channel out = Handshake.server(s, List.of(exchange), shop,
                                Map.of("anna", anna.keys().getPublic()))) {
                    byte[] piece = new byte[Channel.MAX];
                    for (int i = 0; i < PIECES; i++) {
                        out.send(piece);
                    }
                    out.end();
                } catch (Exception e) {
                    IO.println(e);
                }
            });
            try (Socket s = new Socket(listener.getInetAddress(),
                    listener.getLocalPort());
                    Channel in = Handshake.client(s, List.of(exchange), anna,
                            shop.keys().getPublic())) {
                long start = System.nanoTime();
                while (in.receive() != null) { }
                return speed(start);
            }
        }
    }

    static double speed(long start) {
        return (double) PIECES * Channel.MAX / (System.nanoTime() - start) * 1e3;
    }
}
