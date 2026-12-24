package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.ProtocolException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class LineFramingTest {

    private static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }

    @Test
    void bothReadersAgreeOnWellFormedCrLfLines() throws IOException {
        byte[] input = bytes("HELO a\r\nMAIL b\r\n");

        assertThat(LineFraming.lenient(input)).isEqualTo("2 line(s) [HELO a, MAIL b]");
        assertThat(LineFraming.strict(input)).isEqualTo("2 line(s) [HELO a, MAIL b]");
    }

    @Test
    void lenientReaderAcceptsBareCrAndBareLfThatTheStrictReaderRejects() throws IOException {
        byte[] bareCr = bytes("HELO a\rMAIL b\r\n");
        byte[] bareLf = bytes("HELO a\nMAIL b\r\n");

        assertThat(LineFraming.lenient(bareCr)).isEqualTo("2 line(s) [HELO a, MAIL b]");
        assertThat(LineFraming.lenient(bareLf)).isEqualTo("2 line(s) [HELO a, MAIL b]");
        assertThat(LineFraming.strict(bareCr))
                .isEqualTo("rejected after 0 line(s): bare CR at byte 6");
        assertThat(LineFraming.strict(bareLf))
                .isEqualTo("rejected after 0 line(s): bare LF at byte 6");
    }

    @Test
    void lenientReaderTakesAnyLengthStrictReaderStopsAtTheLimit() throws IOException {
        byte[] huge = bytes("A".repeat(100_000));

        assertThat(LineFraming.lenient(huge)).isEqualTo("1 line(s) [100000 chars]");
        assertThat(LineFraming.strict(huge))
                .isEqualTo("rejected after 0 line(s): line longer than 1000 bytes");
    }

    @Test
    void aLineOfExactlyTheMaximumIsAcceptedOneByteMoreIsNot() throws IOException {
        String max = "B".repeat(LineFraming.MAX_LINE);

        assertThat(LineFraming.readLine(new ByteArrayInputStream(bytes(max + "\r\n"))))
                .isEqualTo(max);
        assertThatThrownBy(() -> LineFraming.readLine(
                new ByteArrayInputStream(bytes(max + "C\r\n"))))
                .isInstanceOf(ProtocolException.class)
                .hasMessage("line longer than 1000 bytes");
    }

    @Test
    void cleanEndOfStreamIsNullButEndInsideALineIsAnError() throws IOException {
        assertThat(LineFraming.readLine(new ByteArrayInputStream(new byte[0]))).isNull();
        assertThatThrownBy(() -> LineFraming.readLine(
                new ByteArrayInputStream(bytes("HELO"))))
                .isInstanceOf(EOFException.class)
                .hasMessage("end of stream inside a line");
    }

    @Test
    void rejectionReportsHowManyLinesWereGoodBefore() {
        assertThat(LineFraming.strict(bytes("HELO a\r\nMAIL b\nRCPT c\r\n")))
                .isEqualTo("rejected after 1 line(s): bare LF at byte 6");
    }

    @Test
    void anEmptyLineIsALine() throws IOException {
        assertThat(LineFraming.readLine(new ByteArrayInputStream(bytes("\r\n")))).isEmpty();
    }

    @Test
    void smugglingNeedsTwoReadersThatDisagree() throws IOException {
        // a proxy using readLine sees two commands; a strict server sees none
        byte[] smuggled = bytes("NOOP\nMAIL FROM:<evil@example.org>\r\n");

        assertThat(LineFraming.lenient(smuggled)).startsWith("2 line(s)");
        assertThat(LineFraming.strict(smuggled)).startsWith("rejected after 0 line(s)");
    }
}
