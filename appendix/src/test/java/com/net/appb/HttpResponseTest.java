package com.net.appb;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HttpResponseTest {

    private static String text(ByteBuffer b) {
        return new String(b.array(), 0, b.limit(), StandardCharsets.ISO_8859_1);
    }

    @Test
    void theHeadAndASmallBodyShareOneBuffer() {
        String s = text(HttpResponse.bytes("text/plain", "hi".getBytes()).start(false));

        assertThat(s).startsWith("HTTP/1.1 200 OK\r\n")
                .contains("Content-Type: text/plain\r\n", "Content-Length: 2\r\n",
                        "X-Content-Type-Options: nosniff\r\n")
                .doesNotContain("Connection:", "Allow:")
                .endsWith("\r\n\r\nhi");
    }

    @Test
    void theLastResponseAnnouncesTheClose() {
        assertThat(text(HttpResponse.bytes("text/plain", new byte[0]).start(true)))
                .contains("Connection: close\r\n");
    }

    @Test
    void anErrorHasAReasonTextAndMayNameTheAllowedMethods() {
        String s = text(HttpResponse.error(405, "POST").start(false));
        assertThat(s).startsWith("HTTP/1.1 405 Method Not Allowed\r\n")
                .contains("Allow: POST\r\n").endsWith("\r\n\r\n405 Method Not Allowed\n");
        assertThat(text(HttpResponse.error(431, null).start(false)))
                .startsWith("HTTP/1.1 431 Request Header Fields Too Large\r\n");
    }

    @Test
    void theDateHasTwoDigitsForTheDay() {
        // RFC_1123_DATE_TIME would write "3 Jun"; HTTP wants "03 Jun"
        String s = text(HttpResponse.error(404, null).start(false));
        assertThat(s).containsPattern("Date: [A-Z][a-z]{2}, \\d{2} [A-Z][a-z]{2} \\d{4} "
                + "\\d{2}:\\d{2}:\\d{2} GMT\r\n");
    }

    @Test
    void headOnlyKeepsTheLengthButDropsTheContent(@TempDir Path dir) throws Exception {
        Path file = Files.writeString(dir.resolve("a.txt"), "twelve bytes");
        HttpResponse full = HttpResponse.file("text/plain", FileChannel.open(file));
        assertThat(full.length).isEqualTo(12);

        HttpResponse head = full.headOnly();
        String s = text(head.start(false));
        assertThat(s).contains("Content-Length: 12\r\n").endsWith("\r\n\r\n");
        assertThat(head.file).isNull();
        assertThat(full.file.isOpen()).isFalse();           // headOnly closes the file
    }

    @Test
    void theBudgetGrowsWithTheSizeOfAFile(@TempDir Path dir) throws Exception {
        assertThat(HttpResponse.error(404, null).budgetNanos())
                .isEqualTo(TimeUnit.SECONDS.toNanos(5));

        Path big = dir.resolve("big");
        try (FileChannel c = FileChannel.open(big, StandardOpenOption.CREATE,
                StandardOpenOption.WRITE)) {
            c.write(ByteBuffer.allocate(1), 2_000_000 - 1);   // 2 MB: 20 s more
        }
        try (HttpResponse r = HttpResponse.file("x", FileChannel.open(big))) {
            assertThat(r.budgetNanos()).isEqualTo(TimeUnit.SECONDS.toNanos(5 + 20));
        }
    }
}
