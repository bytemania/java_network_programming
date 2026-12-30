package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class NoConnectionTest {

    @Test
    void eachFailureHasItsOwnException() throws IOException {
        String output = capture(NoConnection::main);

        assertThat(output).containsSubsequence(
                "unknown name", "UnknownHostException",
                "nobody listens", "ConnectException",
                "no answer", "SocketTimeoutException",
                "port in use", "BindException",
                "not our address", "BindException");
        assertThat(output).doesNotContain("no exception");
    }

    @Test
    void anAttemptThatWorksSaysSo() throws IOException {
        assertThat(capture(() -> NoConnection.attempt("fine", () -> { })))
                .startsWith("fine: no exception");
    }

    @Test
    void anAttemptReportsHowLongItWaited() throws IOException {
        String output = capture(() -> NoConnection.attempt("slow", () -> {
            throw new SocketTimeoutException("too late");
        }));

        assertThat(output).matches("(?s)slow, after \\d+ ms\\R    SocketTimeoutException: too late\\R");
    }

    private static String capture(NoConnection.Call call) throws IOException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            call.run();
        } finally {
            System.setOut(original);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
