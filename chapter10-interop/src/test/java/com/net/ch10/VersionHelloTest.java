package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import com.net.ch10.VersionHello.Range;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class VersionHelloTest {

    @Test
    void choosesTheHighestCommonVersionOrNone() {
        Range server = new Range(2, 4);

        assertThat(server.choose(new Range(1, 9))).isEqualTo(4);
        assertThat(server.choose(new Range(1, 2))).isEqualTo(2);   // one in common
        assertThat(server.choose(new Range(3, 3))).isEqualTo(3);
        assertThat(server.choose(new Range(1, 1))).isZero();
        assertThat(server.choose(new Range(5, 6))).isZero();
    }

    @Test
    void anAttackerCanMakeTwoModernProgramsSpeakAnOldVersion() {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            VersionHello.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "              server 1-1  server 1-3  server 3-3",
                "client 1-1     version 1   version 1        none",
                "client 1-2     version 1   version 2        none",
                "client 2-3          none   version 3   version 3",
                "without an attacker: version 3",
                "with an attacker:    version 1",
                "client compares what the server saw: different, stop");
    }
}
