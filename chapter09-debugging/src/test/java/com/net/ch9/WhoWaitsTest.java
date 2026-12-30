package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class WhoWaitsTest {

    @Test
    @Timeout(20)
    void theDumpShowsWhatEachThreadWaitsFor() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            WhoWaits.main();
        } finally {
            System.setOut(original);
        }

        String dump = bytes.toString(StandardCharsets.UTF_8);
        assertThat(thread(dump, "order-16")).contains("Socket.java", "WhoWaits.read");
        assertThat(thread(dump, "order-17")).contains("virtual", "WhoWaits.read");
        assertThat(thread(dump, "order-18")).contains(
                "parking to wait for", "Semaphore$NonfairSync", "WhoWaits.borrow");
    }

    /** The lines from the header of one thread to the header of the next. */
    private static String thread(String dump, String name) {
        int start = dump.indexOf('"' + name + '"');
        assertThat(start).as(name).isNotNegative();
        int next = dump.indexOf("\n#", start);
        return next < 0 ? dump.substring(start) : dump.substring(start, next);
    }
}
