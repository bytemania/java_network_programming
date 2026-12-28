package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

@Timeout(60)
class ReusePortTest {

    /** Runs the program and returns how many connections each of the four listeners got. */
    private static int[] run(int connections) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            ReusePort.main(new String[] {"" + connections});
        } finally {
            System.setOut(console);
        }
        Matcher m = Pattern.compile(".+, " + connections + " connections: \\[(.+)]")
                .matcher(bytes.toString().strip());
        assertThat(m.matches()).as(bytes.toString()).isTrue();
        return Arrays.stream(m.group(1).split(", ")).mapToInt(Integer::parseInt).toArray();
    }

    @Test
    void everyConnectionIsAcceptedByOneOfTheFourListeners() throws Exception {
        int[] accepted = run(200);
        assertThat(accepted).hasSize(4);
        assertThat(Arrays.stream(accepted).sum()).isEqualTo(200);
    }

    @Test
    @EnabledOnOs(OS.MAC)
    void onMacOsTheLastListenerGetsThemAll() throws Exception {
        assertThat(run(100)).containsExactly(0, 0, 0, 100);
    }
}
