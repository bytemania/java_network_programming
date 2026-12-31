package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
    void aDamagedRecordWithGoodOnesBehindItIsRefusedAndNothingIsCut() throws IOException {
        Path path = folder.resolve("desk.journal");
        write(path, 1001, 1002, 1003);
        damage(path, 1);

        assertThatThrownBy(() -> read(path)).isInstanceOf(IOException.class)
                .hasMessage("damaged record at byte " + Journal.RECORD);
        assertThat(Files.size(path)).isEqualTo(3 * Journal.RECORD);
    }

    @Test
    void aDamagedLastRecordThatIsCompleteIsRefusedToo() throws IOException {
        Path path = folder.resolve("desk.journal");
        write(path, 1001, 1002);
        damage(path, 1);

        assertThatThrownBy(() -> read(path))
                .hasMessage("damaged record at byte " + Journal.RECORD);
        assertThat(Files.size(path)).isEqualTo(2 * Journal.RECORD);
    }

    /** Within one JVM the lock is refused with an exception; another program gets null. */
    @Test
    void aJournalThatIsOpenCannotBeOpenedAgain() throws IOException {
        Path path = folder.resolve("desk.journal");
        try (Journal _ = new Journal(path)) {
            assertThatThrownBy(() -> new Journal(path))
                    .isInstanceOf(java.nio.channels.OverlappingFileLockException.class);
        }
        new Journal(path).close();                           // free again
    }

    /** Changes one byte of the cents of this record. */
    private static void damage(Path path, int record) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        bytes[record * Journal.RECORD + 11]++;
        Files.write(path, bytes);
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
