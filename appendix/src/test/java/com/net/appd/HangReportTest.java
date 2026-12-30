package com.net.appd;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** One recording of MoodyShop, read by HangReport and by JfrServer. */
@Timeout(60)
class HangReportTest {

    private static Path recording;

    @BeforeAll
    static void record() throws Exception {
        recording = HangReport.demoRecording();          // twelve seconds
    }

    @Test
    void oneThreadReadsAndTheOthersWaitForTheLock() throws Exception {
        List<String> waits = HangReport.longWaits(recording);

        assertThat(waits).anyMatch(l -> l.contains("reads from port"));
        assertThat(waits).anyMatch(
                l -> l.contains("waits for MoodyShop$Stock, owner order-"));
        // Each line begins with the time; two waits may start in the same millisecond
        assertThat(waits).extracting(l -> l.substring(0, 12)).isSorted();
    }

    @Test
    void theServerAnswersEveryRequestWithAnIdAndNoNote() throws Exception {
        List<String> answers = serve(recording,
                "{\"id\":1,\"method\":\"initialize\"}",
                "{\"method\":\"notifications/initialized\"}",
                "{\"id\":2,\"method\":\"tools/list\"}",
                "{\"id\":3,\"method\":\"tools/call\",\"params\":{\"name\":\"long_waits\"}}",
                "{\"id\":4,\"method\":\"tools/call\",\"params\":{\"name\":\"thread_dump\"}}",
                "{\"id\":5,\"method\":\"server/discover\"}");

        assertThat(answers).hasSize(5);
        assertThat(answers.get(0)).contains("\"id\":1,", "\"protocolVersion\"");
        assertThat(answers.get(1)).contains("long_waits", "thread_dump");
        assertThat(answers.get(2)).contains("reads from port").doesNotContain("isError");
        assertThat(answers.get(3)).contains("Full thread dump");
        assertThat(answers.get(4)).contains("-32601");
    }

    @Test
    void aMissingFileOrToolIsAnAnswerToo() {
        String request = "{\"id\":1,\"params\":{\"name\":\"long_waits\"}}";

        assertThat(JfrServer.call(request, Path.of("no-such.jfr"))).contains("isError");
        assertThat(JfrServer.call("{\"name\":\"rm\"}", recording))
                .contains("unknown tool", "isError");
    }

    @Test
    void escapingKeepsAnAnswerOnOneLine() {
        assertThat(JfrServer.escape("a\n\"b\"\\'\u00e9"))
                .isEqualTo("a\\u000a\\u0022b\\u0022\\u005c\\u0027\\u00e9");
    }

    private static List<String> serve(Path file, String... requests) {
        InputStream in = System.in;
        PrintStream out = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setIn(new ByteArrayInputStream(
                String.join("\n", requests).getBytes(StandardCharsets.UTF_8)));
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            JfrServer.main(new String[] {file.toString()});
        } finally {
            System.setIn(in);
            System.setOut(out);
        }
        return bytes.toString(StandardCharsets.UTF_8).lines().toList();
    }
}
