package com.net.ch11;

import java.io.IOException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Stream;

/** A folder with the payments that have no receipt yet, one file for each. */
class Outbox {

    private final Path folder;

    Outbox(Path folder) {
        this.folder = folder;
    }

    /** First store the payment, and only then send it. */
    void add(long number, int cents) throws IOException {
        Path half = folder.resolve(number + ".tmp");
        Files.write(half, ByteBuffer.allocate(4).putInt(cents).array());
        Files.move(half, folder.resolve(number + ".pay"),
                StandardCopyOption.ATOMIC_MOVE);
    }

    /** Sends everything that waits. Can be called again and again. */
    void sendAll(int port, boolean crash) throws IOException {
        for (Path file : waiting()) {
            String name = file.getFileName().toString().replace(".pay", "");
            try {
                long number = Long.parseLong(name);
                int cents = ByteBuffer.wrap(Files.readAllBytes(file)).getInt();
                long receipt = UnknownResult.pay(port, number, cents, 1_000);
                IO.println("  " + number + ": receipt " + receipt);
                if (crash) {
                    Runtime.getRuntime().halt(1);        // the file is still there
                }
                if (receipt == CashDesk.REFUSED) {       // do not ask again
                    putAside(file, name);
                } else {
                    Files.delete(file);
                }
            } catch (NumberFormatException | BufferUnderflowException e) {
                IO.println("  " + name + ": not a payment");
                putAside(file, name);
            } catch (IOException e) {
                IO.println("  " + name + ": unknown, stays in the box");
            }
        }
    }

    private void putAside(Path file, String name) throws IOException {
        Files.move(file, folder.resolve(name + ".failed"),
                StandardCopyOption.REPLACE_EXISTING);
    }

    /** The payments in the box, in the order of their file names. */
    List<Path> waiting() throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(f -> f.toString().endsWith(".pay")).sorted().toList();
        }
    }

    static void main(String[] args) throws IOException {
        if (args.length == 0) {
            demo();
            return;
        }
        Outbox box = new Outbox(Path.of(args[0]));
        box.sendAll(Integer.parseInt(args[1]), args.length > 2 && args[2].equals("crash"));
    }

    /** Without arguments: one payment in a temporary folder, sent to a desk of its own. */
    private static void demo() throws IOException {
        Path folder = Files.createTempDirectory("outbox");
        Outbox box = new Outbox(folder);
        box.add(1001, 320);
        try (CashDesk desk = new OnceDesk(0)) {
            box.sendAll(desk.port(), false);
            IO.println("  still waiting: " + box.waiting().size()
                    + ", cents taken: " + desk.charged());
        }
        Files.delete(folder);
    }
}
