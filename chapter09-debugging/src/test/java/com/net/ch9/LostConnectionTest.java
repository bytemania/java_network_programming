package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class LostConnectionTest {

    @Test
    void eachStoryEndsInItsOwnWay() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            LostConnection.main();
        } finally {
            System.setOut(original);
        }

        // The texts of the operating system differ; the classes and results do not.
        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).satisfiesExactly(
                line -> assertThat(line).startsWith("silence")
                        .contains("SocketTimeoutException"),
                line -> assertThat(line).startsWith("peer closed").endsWith("read -1"),
                line -> assertThat(line).startsWith("peer reset").contains("SocketException"),
                line -> assertThat(line).startsWith("writing too late")
                        .contains("SocketException"),
                line -> assertThat(line).startsWith("we closed it")
                        .endsWith("SocketException: Socket closed"));
    }
}
