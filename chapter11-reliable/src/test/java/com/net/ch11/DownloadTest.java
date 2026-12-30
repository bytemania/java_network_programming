package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(60)
class DownloadTest {

    @Test
    void onlyContinuingGetsTheFileOverShortConnections() throws IOException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            Download.main();
        } finally {
            System.setOut(original);
        }

        // the seed is fixed: the same file and the same breaks each time
        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "from the start          20 tries,   6429275 bytes sent, file is right: false",
                "continue                 3 tries,   1000000 bytes sent, file is right: true",
                "continue, file changes   5 tries,   1688176 bytes sent, file is right: true");
    }

    @Test
    void aWrongBeginningIsFoundByTheHashAndThrownAway(@TempDir Path folder)
            throws IOException {
        byte[] file = "0123456789".getBytes();
        Path part = folder.resolve("file.part");
        Files.writeString(part, "abcd");                    // not the start of this file
        byte[] hash = FileDesk.sha256(file);                // but the client thinks so

        try (FileDesk desk = new FileDesk(file, () -> 100)) {
            int port = desk.listener.getLocalPort();

            assertThat(Download.fetch(port, part, hash)).isFalse();
            assertThat(part).isEmptyFile();
            assertThat(Download.fetch(port, part, hash)).isTrue();
        }
        assertThat(Files.readAllBytes(part)).isEqualTo(file);
    }
}
