package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class StreamStackTest {

    private static final byte[] BODY = "hello, framing".getBytes(StandardCharsets.US_ASCII);

    private final ByteArrayOutputStream sink = new ByteArrayOutputStream();
    private final StreamStack.Counter counter = new StreamStack.Counter(sink);

    @Test
    void writeBytesCostsOneCallPerCharacter() throws Exception {
        DataOutputStream d = new DataOutputStream(counter);
        d.writeInt(BODY.length);
        d.writeBytes("hello, framing");

        assertThat(counter.calls).isEqualTo(15);          // 1 for the int, 14 characters
        assertThat(counter.bytes).isEqualTo(18);
    }

    @Test
    void writeOfAByteArrayCostsTwoCalls() throws Exception {
        DataOutputStream d = new DataOutputStream(counter);
        d.writeInt(BODY.length);
        d.write(BODY);

        assertThat(counter.calls).isEqualTo(2);
        assertThat(counter.bytes).isEqualTo(18);
    }

    @Test
    void aBufferHoldsTheFrameUntilFlushAndThenSendsItInOneCall() throws Exception {
        DataOutputStream d = new DataOutputStream(new BufferedOutputStream(counter));
        d.writeInt(BODY.length);
        d.write(BODY);

        assertThat(counter.calls).isZero();
        assertThat(sink.size()).isZero();                 // nothing sent without flush

        d.flush();

        assertThat(counter.calls).isEqualTo(1);
        assertThat(counter.bytes).isEqualTo(18);
        assertThat(sink.size()).isEqualTo(18);
    }

    @Test
    void printWriterWithAutoflushSendsALineInOneCall() {
        PrintWriter p = new PrintWriter(new OutputStreamWriter(counter,
                StandardCharsets.US_ASCII), true);
        p.println("hello, framing");

        assertThat(counter.calls).isEqualTo(1);
        assertThat(counter.bytes).isEqualTo(15);          // 14 characters and a newline
    }

    @Test
    void reportFormatsLikeTheBook() throws Exception {
        counter.write(new byte[18], 0, 18);

        assertThat(StreamStack.report("Buffered, after flush", counter))
                .isEqualTo("Buffered, after flush                        1 write call(s), 18 bytes");
    }

    @Test
    void runPrintsTheBooksSevenLinesAndShowsWhoHidesErrors() throws Exception {
        List<String> log = new ArrayList<>();

        StreamStack.run(log::add);

        assertThat(log).hasSize(7);
        assertThat(log.get(0)).endsWith("15 write call(s), 18 bytes");
        assertThat(log.get(1)).endsWith(" 2 write call(s), 18 bytes");
        assertThat(log.get(2)).endsWith(" 0 write call(s),  0 bytes");
        assertThat(log.get(3)).endsWith(" 1 write call(s), 18 bytes");
        assertThat(log.get(4)).endsWith(" 1 write call(s), 15 bytes");
        assertThat(log.get(5))
                .isEqualTo("PrintWriter after reset: no exception, checkError() = true");
        assertThat(log.get(6)).startsWith("BufferedWriter after reset: java.net.SocketException:");
    }
}
