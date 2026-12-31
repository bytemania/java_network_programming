package com.net.ch11;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/** The sender crashes between the receipt and the next step. */
public class OutboxTest {

    static void main() throws Exception {
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        Path folder = Files.createTempDirectory("outbox");
        Outbox box = new Outbox(folder);
        Files.createFile(folder.resolve("1000.pay"));    // empty: no payment
        box.add(1001, 320);
        box.add(1002, -5);                               // no desk accepts this
        box.add(1003, 450);
        try (CashDesk desk = new OnceDesk(0)) {
            for (String mode : new String[] {"crash", "normal"}) {
                IO.println("sender starts (" + mode + ")");
                new ProcessBuilder(java.toString(),
                        "-cp", System.getProperty("java.class.path"),
                        Outbox.class.getName(), folder.toString(),
                        "" + desk.port(), mode).inheritIO().start().waitFor();
                IO.println("  still waiting: " + box.waiting().size()
                        + ", cents taken: " + desk.charged());
            }
        }
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.sorted().toList()) {
                IO.println("left in the folder: " + file.getFileName());
                Files.delete(file);
            }
        }
        Files.delete(folder);
    }
}
