package com.net.ch12;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Sends a file of 1,000,000 bytes twice. The second time, the line is cut. */
public class FileTransfer {

    static void main() throws Exception {
        Path folder = Files.createTempDirectory("teashop");
        Path source = folder.resolve("price-list.bin");
        byte[] content = new byte[1_000_000];
        new Random(12).nextBytes(content);
        Files.write(source, content);
        Identity shop = Identity.create("shop", "Ed25519");
        Identity anna = Identity.create("anna", "Ed25519");
        run("good line", shop, anna, source, folder.resolve("good.bin"), 1_000);
        run("cut line", shop, anna, source, folder.resolve("cut.bin"), 40);
    }

    /** The line is cut in place of frame number cutAt from the shop. */
    static void run(String name, Identity shop, Identity anna, Path source,
            Path target, int cutAt) throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50,
                InetAddress.getLoopbackAddress());
                Attacker line = new Attacker(listener.getLocalPort(),
                        (up, n, f) -> up || n < cutAt ? List.of(f) : null)) {
            Thread.ofVirtual().start(() -> serve(listener, shop, anna, source));
            String result = "complete";
            try (Socket s = new Socket(InetAddress.getLoopbackAddress(),
                    line.listener.getLocalPort());
                    Channel channel = Handshake.client(s, Trade.NAMES, anna,
                            shop.keys().getPublic())) {
                FileReceiver.receive(channel, target, 10_000_000);
            } catch (Exception e) {
                result = e.getClass().getSimpleName();
            }
            Path part = Path.of(target + ".part");
            IO.println("%s: %s, file %s, part %s".formatted(name, result,
                    Files.exists(target) ? Files.size(target) + " bytes, equal: "
                            + (Files.mismatch(source, target) < 0) : "none",
                    Files.exists(part) ? Files.size(part) + " bytes" : "none"));
        }
    }

    /** The shop: one customer, one file. */
    static void serve(ServerSocket listener, Identity shop, Identity anna,
            Path file) {
        try (Socket s = listener.accept();
                Channel channel = Handshake.server(s, Trade.NAMES, shop,
                        Map.of("anna", anna.keys().getPublic()))) {
            FileSender.send(channel, file);
        } catch (Exception e) {
            // the receiver reports it
        }
    }
}
