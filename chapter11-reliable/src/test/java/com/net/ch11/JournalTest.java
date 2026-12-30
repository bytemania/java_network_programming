package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.ReadableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JournalTest {

    @TempDir
    Path folder;

    @Test
    void thePaymentsAreThereAfterOpeningAgain() throws IOException {
        Path path = folder.resolve("desk.journal");
        write(path, 1001, 1002);

        assertThat(read(path)).containsExactly(Map.entry(1001L, 320), Map.entry(1002L, 320));
        assertThat(Files.size(path)).isEqualTo(2 * Journal.RECORD);
    }

    @Test
    void aHalfRecordAtTheEndIsCutOffAndTheNextOneFollows() throws IOException {
        Path path = folder.resolve("desk.journal");
        write(path, 1001);
        byte[] half = Arrays.copyOf(Journal.record(1002, 320).array(), 9);
        Files.write(path, half, StandardOpenOption.APPEND);

        assertThat(read(path)).containsOnlyKeys(1001L);
        assertThat(Files.size(path)).isEqualTo(Journal.RECORD);
        write(path, 1003);
        assertThat(read(path)).containsOnlyKeys(1001L, 1003L);
    }

    @Test
    void aWrongChecksumEndsTheReading() throws IOException {
        Path path = folder.resolve("desk.journal");
        write(path, 1001, 1002, 1003);
        byte[] bytes = Files.readAllBytes(path);
        bytes[Journal.RECORD + 11]++;                        // the cents of 1002
        Files.write(path, bytes);

        // 1003 is lost too: nothing behind a bad record is read
        assertThat(read(path)).containsOnlyKeys(1001L);
        assertThat(Files.size(path)).isEqualTo(Journal.RECORD);
    }

    @Test
    void aReadOfAFewBytesIsNotTheEndOfTheFile() throws IOException {
        ByteBuffer record = ByteBuffer.allocate(Journal.RECORD);

        assertThat(Journal.fill(fiveBytesAtATime(16), record)).isTrue();
        assertThat(record.hasRemaining()).isFalse();
        assertThat(Journal.fill(fiveBytesAtATime(9), record.clear())).isFalse();
    }

    private static void write(Path path, long... numbers) throws IOException {
        try (Journal journal = new Journal(path)) {
            journal.readAll();                               // goes to the end
            for (long number : numbers) {
                journal.append(number, 320);
            }
        }
    }

    private static Map<Long, Integer> read(Path path) throws IOException {
        try (Journal journal = new Journal(path)) {
            return journal.readAll();
        }
    }

    /** A channel with so many bytes, that gives at most five for each read. */
    private static ReadableByteChannel fiveBytesAtATime(int size) {
        return new ReadableByteChannel() {
            private int left = size;

            @Override
            public int read(ByteBuffer b) {
                if (left == 0) {
                    return -1;
                }
                int n = Math.min(Math.min(5, left), b.remaining());
                b.put(new byte[n]);
                left -= n;
                return n;
            }

            @Override
            public boolean isOpen() {
                return true;
            }

            @Override
            public void close() {
            }
        };
    }
}
