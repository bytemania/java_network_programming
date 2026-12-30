package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

@EnabledOnOs(OS.MAC)
class KernelViewTest {

    @Test
    void netstatShowsTheThreeSicknesses() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            KernelView.main();
        } finally {
            System.setOut(original);
        }
        String output = bytes.toString(StandardCharsets.UTF_8);

        String[] parts = output.split("(?m)^[123]\\. .*\\R");
        assertThat(parts).hasSize(4);
        assertThat(parts[1]).contains("CLOSE_WAIT", "FIN_WAIT_2");
        assertThat(queues(parts[2])).anyMatch(q -> q.get(0) == 1_000 && q.get(1) == 0);
        assertThat(queues(parts[3])).anyMatch(q -> q.get(0) > 1_000)
                .anyMatch(q -> q.get(1) > 0);
    }

    /** Recv-Q and Send-Q of every netstat line in the text. */
    private static List<List<Long>> queues(String text) {
        return text.lines().map(line -> Arrays.stream(line.trim().split("\\s+"))
                        .skip(1).limit(2).map(Long::parseLong).toList())
                .toList();
    }
}
