package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DumpReaderTest {

    @Test
    void aThreadInWaitDoesNotHoldTheLockThatItShows() {
        String waiting = "- waiting on <0x1>\n- locked <0x1>";
        String locking = "- locked <0x1>\n- waiting to re-lock in wait() <0x1>";

        org.assertj.core.api.Assertions.assertThat(DumpReader.givenBack(waiting, "0x1"))
                .isTrue();
        org.assertj.core.api.Assertions.assertThat(DumpReader.givenBack(locking, "0x1"))
                .isTrue();
        org.assertj.core.api.Assertions.assertThat(
                DumpReader.givenBack("- locked <0x1>", "0x1")).isFalse();
    }

    @Test
    void theSampleDumpsShowTheChainTheCircleAndTheBusyThread() throws Exception {
        List<String> lines = read();

        assertThat(lines).hasSize(8);
        assertThat(line(lines, "order-1")).contains("RUNNABLE", "cpu +    0 ms",
                "HungShop.askPrice(HungShop.java:62)").doesNotContain("<-");
        assertThat(line(lines, "order-2")).contains("BLOCKED").endsWith("<- order-1");
        assertThat(line(lines, "order-3")).contains("BLOCKED").endsWith("<- order-1");
        assertThat(line(lines, "refund")).endsWith("<- invoice");
        assertThat(line(lines, "invoice")).endsWith("<- refund");
        assertThat(line(lines, "report")).containsPattern("cpu \\+ *\\d{4,} ms");
        assertThat(line(lines, "mailer")).contains("WAITING", "cpu +    0 ms");
    }

    @Test
    void skipsThreadsWithoutOurCodeAndCopesWithANewOne(@TempDir Path dir) throws Exception {
        Path before = Files.writeString(dir.resolve("a.txt"), "");
        Path after = Files.writeString(dir.resolve("b.txt"), """
                "Finalizer" #9 daemon prio=8 cpu=1.00ms elapsed=2.00s
                   java.lang.Thread.State: RUNNABLE
                \tat java.lang.ref.Finalizer.run(Finalizer.java:1)

                "new-one" #10 daemon prio=5 cpu=7.00ms elapsed=2.00s
                   java.lang.Thread.State: RUNNABLE
                \tat com.net.ch9.HungShop.count(HungShop.java:80)
                """);

        // No earlier dump of this thread, so there is no difference to show
        assertThat(read(before.toString(), after.toString())).containsExactly(
                "new-one  RUNNABLE      cpu +    0 ms  HungShop.count(HungShop.java:80)");
    }

    private static List<String> read(String... args) throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            DumpReader.main(args);
        } finally {
            System.setOut(original);
        }
        return bytes.toString(StandardCharsets.UTF_8).lines().toList();
    }

    private static String line(List<String> lines, String thread) {
        return lines.stream().filter(l -> l.startsWith(thread + " ")).findFirst()
                .orElseThrow(() -> new AssertionError("no line for " + thread));
    }
}
