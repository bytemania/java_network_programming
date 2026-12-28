package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.Socket;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class OpenOrClosedTest {

    /** Name, messages, median, 99 % and maximum; the decimal mark depends on the locale. */
    private static final Pattern LINE = Pattern.compile(
            "(waits|has a plan) +(\\d+) +([\\d.,]+) ms +([\\d.,]+) ms +([\\d.,]+) ms");

    @Test
    void theServerStandsStillOnceAtMessage400() throws Exception {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), OpenOrClosed.server())) {
            s.setSoTimeout(5_000);
            DataInputStream in = new DataInputStream(s.getInputStream());
            for (int i = 1; i <= 401; i++) {
                long start = System.nanoTime();
                s.getOutputStream().write(new byte[8]);
                in.readLong();
                long ms = (System.nanoTime() - start) / 1_000_000;
                if (i == 400) {
                    assertThat(ms).isGreaterThanOrEqualTo(500);
                } else {
                    assertThat(ms).isLessThan(500);
                }
            }
        }
    }

    @Test
    void onlyTheClientWithAPlanSeesThePauseInItsPercentiles() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            OpenOrClosed.main();
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(3);
        Matcher waits = match(lines.get(1));
        Matcher plan = match(lines.get(2));
        assertThat(plan.group(2)).isEqualTo("1200");
        assertThat(number(waits, 5)).isGreaterThanOrEqualTo(500);    // one slow answer
        assertThat(number(plan, 5)).isGreaterThanOrEqualTo(400);
        assertThat(number(plan, 4)).isGreaterThan(200);              // 99 %: many slow ones
        assertThat(number(waits, 4)).isLessThan(number(plan, 4));
    }

    private static Matcher match(String line) {
        Matcher m = LINE.matcher(line);
        assertThat(m.matches()).as(line).isTrue();
        return m;
    }

    private static double number(Matcher m, int group) {
        return Double.parseDouble(m.group(group).replace(',', '.'));
    }
}
