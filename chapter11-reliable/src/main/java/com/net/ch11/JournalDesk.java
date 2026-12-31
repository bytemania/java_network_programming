package com.net.ch11;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Map;

/** A desk that finds its memory again after a crash. It can crash on purpose. */
class JournalDesk extends CashDesk {

    private final Path path;
    private final String crash;
    final Journal journal;
    private final Map<Long, Integer> payments;
    private boolean stopped;                         // a record could not be written

    JournalDesk(Path path, String crash) throws IOException {
        Journal file = new Journal(path);
        this.path = path;
        this.crash = crash;
        journal = file;
        payments = file.readAll();                   // first the memory
        super(0);                                    // and only then the clients
    }

    @Override
    synchronized long pay(long number, int cents) throws IOException {
        if (stopped) {
            throw new IOException("the desk has stopped");
        }
        crashIf("before");
        if (!payments.containsKey(number)) {
            if (crash.equals("half")) {              // the power fails while writing
                byte[] record = Journal.record(number, cents).array();
                Files.write(path, Arrays.copyOf(record, 9),
                        StandardOpenOption.APPEND);
            }
            crashIf("half");
            try {
                journal.append(number, cents);       // this is the payment
            } catch (IOException e) {
                stop();                              // never write behind a broken record
                throw e;
            }
            payments.put(number, cents);
        }
        crashIf("after");
        return number;                               // the receipt
    }

    /** Not in the book: also gives up the file and its lock. */
    @Override
    public void close() throws IOException {
        super.close();
        journal.close();
    }

    /** No more payments: the next start reads the journal and cuts off what is broken. */
    private void stop() throws IOException {
        stopped = true;
        close();
    }

    /** Ends the JVM at once, if this is the place where it shall crash. */
    private void crashIf(String place) {
        if (crash.equals(place)) {
            Runtime.getRuntime().halt(1);            // no cleaning up, no goodbye
        }
    }

    static void main(String[] args) throws Exception {
        // without arguments: a new journal in a temporary file, and no crash
        Path path = args.length > 0 ? Path.of(args[0])
                : Files.createTempFile("desk", ".journal");
        if (args.length == 0) {
            path.toFile().deleteOnExit();
        }
        JournalDesk desk = new JournalDesk(path, args.length > 1 ? args[1] : "never");
        IO.println(desk.port() + " " + desk.payments);
        Thread.sleep(10_000);                        // then it ends by itself
        desk.close();
    }
}
