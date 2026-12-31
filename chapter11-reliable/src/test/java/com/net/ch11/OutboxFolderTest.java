package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/** The class Outbox. OutboxTest is the name of a program of the book. */
@Timeout(20)
class OutboxFolderTest {

    @TempDir
    Path folder;

    @Test
    void aReceiptEmptiesTheBoxAndARefusalIsPutAside() throws IOException {
        Outbox box = new Outbox(folder);
        box.add(1001, 320);
        box.add(1002, -5);                                   // no desk accepts this

        try (CashDesk desk = new OnceDesk(0)) {
            box.sendAll(desk.port(), false);
            box.sendAll(desk.port(), false);                 // nothing left to send

            assertThat(desk.charged()).isEqualTo(320);
        }
        assertThat(box.waiting()).isEmpty();
        assertThat(names()).containsExactly("1002.failed");
    }

    @Test
    void withoutAnAnswerThePaymentStaysAndIsPaidOnceLater() throws IOException {
        Outbox box = new Outbox(folder);
        box.add(1001, 320);
        var losses = new java.util.ArrayDeque<>(List.of(
                LossyLink.Loss.ANSWER, LossyLink.Loss.NONE));

        try (CashDesk desk = new OnceDesk(0);
                LossyLink link = new LossyLink(desk.port(), losses::remove)) {
            box.sendAll(link.port(), false);
            assertThat(names()).containsExactly("1001.pay");

            box.sendAll(link.port(), false);
            assertThat(names()).isEmpty();
            assertThat(desk.charged()).isEqualTo(320);       // the same number
        }
    }

    @Test
    void aFileThatIsNotAPaymentIsPutAsideAndTheOthersAreSent() throws IOException {
        Outbox box = new Outbox(folder);
        Files.createFile(folder.resolve("1000.pay"));        // empty
        Files.write(folder.resolve("abc.pay"), new byte[4]); // no number
        box.add(1001, 320);

        try (CashDesk desk = new OnceDesk(0)) {
            box.sendAll(desk.port(), false);

            assertThat(desk.charged()).isEqualTo(320);
        }
        assertThat(names()).containsExactly("1000.failed", "abc.failed");
    }

    private List<String> names() throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(f -> f.getFileName().toString()).sorted().toList();
        }
    }
}
