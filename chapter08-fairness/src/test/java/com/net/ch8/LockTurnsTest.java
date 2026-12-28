package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class LockTurnsTest {

    /** Numbers may have grouping and decimal marks of the locale. */
    private static final Pattern LINE = Pattern.compile("(unfair \\(default\\)|fair) +"
            + "(\\S+) turns, +(\\S+) to +(\\S+) each, longest wait +[\\d.,]+ ms");

    @Test
    void theFairLockServesEveryoneButIsHandedOverLessOften() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            LockTurns.main();
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(2);
        String unfair = lines.get(0), fair = lines.get(1);
        assertThat(count(fair, 2)).isLessThan(count(unfair, 2));
        // All get turns. Usually within 1 % of each other, but on a busy machine the
        // threads may not all run for the whole two seconds.
        assertThat(count(fair, 3)).isGreaterThan(count(fair, 4) / 3);
    }

    private static long count(String line, int group) {
        Matcher m = LINE.matcher(line);
        assertThat(m.matches()).as(line).isTrue();
        return Long.parseLong(m.group(group).replaceAll("\\D", ""));
    }
}
