package com.net.appd;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;

import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

class WatchdogTest {

    @Test
    @Timeout(30)
    void theHangingRequestIsInTheSavedRecording(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("stuck.jfr");

        Watchdog.main(new String[] {file.toString()});

        List<RecordedEvent> stuck = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("shop.Stuck"))
                .toList();
        assertThat(stuck).hasSize(1);
        assertThat(stuck.getFirst().getString("request")).isEqualTo("order-17");
        assertThat(stuck.getFirst().getLong("millis")).isGreaterThan(2_000);
        // Line 49 is the read, as in the book
        assertThat(stuck.getFirst().getString("place"))
                .contains("Watchdog.handle(Watchdog.java:49)");
    }
}
