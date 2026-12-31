package com.net.appd;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import jdk.jfr.Configuration;
import jdk.jfr.Recording;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(30)
class ThreeReadsTest {

    @TempDir
    Path folder;

    /** A read that ends with an error leaves no event, so the report does not show it. */
    @Test
    void onlyTheAnsweredReadIsInTheReport() throws Exception {
        Path file = folder.resolve("three.jfr");
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try (Recording recording =
                     new Recording(Configuration.getConfiguration("default"))) {
            recording.start();
            ThreeReads.main(new String[0]);
            recording.stop();
            recording.dump(file);
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "answer: the read is over",
                "timeout: java.net.SocketTimeoutException: Read timed out",
                "close: java.net.SocketException: Socket closed");
        assertThat(HangReport.longWaits(file))
                .filteredOn(line -> line.contains("reads from port"))
                .singleElement().asString().contains("answer");
    }
}
