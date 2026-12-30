package com.net.ch11;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** What does it cost to wait for the disk? */
public class ForceCost {

    static final int RECORDS = 1_000;

    static void main() throws IOException {
        for (int round = 0; round < 2; round++) {    // the first one warms up
            for (int group : new int[] {1, 10, 100, 0}) {
                double micros = measure(group) / 1_000.0 / RECORDS;
                if (round == 1) {
                    IO.println("%-26s %8.1f microseconds per payment".formatted(
                            group == 0 ? "never forced"
                                    : "forced after each " + group, micros));
                }
            }
        }
    }

    /** Writes the records and forces after each group (0: never). Returns nanoseconds. */
    static long measure(int group) throws IOException {
        Path path = Files.createTempFile("force", ".journal");
        try (FileChannel file = FileChannel.open(path, StandardOpenOption.WRITE)) {
            long start = System.nanoTime();
            for (int i = 1; i <= RECORDS; i++) {
                ByteBuffer record = Journal.record(i, 320);
                file.write(record);
                if (group > 0 && i % group == 0) {
                    file.force(false);
                }
            }
            return System.nanoTime() - start;
        } finally {
            Files.delete(path);
        }
    }
}
