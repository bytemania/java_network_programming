package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Timeout(30)
class JournalDeskTest {

    @TempDir
    Path folder;

    @Test
    void anotherDeskOnTheSameFileRemembersThePayment() throws IOException {
        Path file = folder.resolve("desk.journal");
        try (JournalDesk desk = new JournalDesk(file, "never")) {
            assertThat(desk.pay(1001, 320)).isEqualTo(1001);  // the receipt
            assertThat(desk.pay(1001, 320)).isEqualTo(1001);
        }
        try (JournalDesk desk = new JournalDesk(file, "never")) {
            assertThat(desk.pay(1001, 320)).isEqualTo(1001);
        }

        assertThat(Files.size(file)).isEqualTo(Journal.RECORD);
    }

    @Test
    void stopsAfterARecordThatCouldNotBeWritten() throws IOException {
        try (JournalDesk desk = new JournalDesk(folder.resolve("desk.journal"), "never")) {
            desk.pay(1001, 320);
            desk.journal.close();                            // the next append fails

            assertThatThrownBy(() -> desk.pay(1002, 320)).isInstanceOf(IOException.class);
            assertThatThrownBy(() -> desk.pay(1001, 320)).hasMessage("the desk has stopped");
            assertThatThrownBy(() -> UnknownResult.pay(desk.port(), 1003, 320, 1_000))
                    .isInstanceOf(IOException.class);
        }
    }

    /** A real process, ended with halt. Is the payment in the file afterwards? */
    @ParameterizedTest
    @CsvSource({"before, 0", "half, 9", "after, 16"})
    void aCrashLosesTheAnswerAndLeavesNothingAPartOrTheWholeRecord(
            String crash, long bytes) throws Exception {
        Path file = folder.resolve("desk.journal");
        Process desk = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"),
                JournalDesk.class.getName(), file.toString(), crash)
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try (BufferedReader out = desk.inputReader()) {
            int port = Integer.parseInt(out.readLine().split(" ")[0]);

            assertThatThrownBy(() -> UnknownResult.pay(port, 1001, 320, 5_000))
                    .isInstanceOf(IOException.class);
            assertThat(desk.waitFor()).isEqualTo(1);
        } finally {
            desk.destroyForcibly().waitFor();
        }

        assertThat(Files.size(file)).isEqualTo(bytes);
        try (Journal journal = new Journal(file)) {
            assertThat(journal.readAll()).isEqualTo(
                    bytes == Journal.RECORD ? Map.of(1001L, 320) : Map.of());
        }
    }
}
