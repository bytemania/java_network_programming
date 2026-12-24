package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class WindowFillTest {

    @Test
    void filterKeepsTheHeaderAndTheLinesOfThePortOnMacOs() {
        List<String> lines = List.of(
                "Active Internet connections (including servers)",
                "Proto Recv-Q Send-Q  Local Address          Foreign Address        (state)",
                "tcp4  335872      0  127.0.0.1.56942        127.0.0.1.56943        ESTABLISHED",
                "tcp4       0  81608  127.0.0.1.56943        127.0.0.1.56942        ESTABLISHED",
                "tcp4       0      0  127.0.0.1.569420       *.*                    LISTEN");

        assertThat(WindowFill.filter(lines, 56942, true)).containsExactly(
                "Proto Recv-Q Send-Q Local Address Foreign Address (state)",
                "tcp4 335872 0 127.0.0.1.56942 127.0.0.1.56943 ESTABLISHED",
                "tcp4 0 81608 127.0.0.1.56943 127.0.0.1.56942 ESTABLISHED");
    }

    @Test
    void filterUsesColonSeparatedPortsOnLinux() {
        List<String> lines = List.of(
                "State Recv-Q Send-Q Local Address:Port Peer Address:Port",
                "ESTAB 335872 0 127.0.0.1:56942 127.0.0.1:56943",
                "ESTAB 0 81608 127.0.0.1:56943 127.0.0.1:56942",
                "ESTAB 0 0 127.0.0.1:569420 127.0.0.1:1");

        assertThat(WindowFill.filter(lines, 56942, false)).hasSize(3);
    }

    @Test
    void theWriterBlocksOnceTheBuffersAreFullAndThenFollowsTheReader() throws Exception {
        List<String> log = new ArrayList<>();

        WindowFill.Result r = WindowFill.run(WindowFill.BUFFER, 200, 20, log::add);

        // the kernel took some bytes, but not for ever: both buffers are bounded
        assertThat(r.blockedAfter()).isBetween(64L * 1024, 16L * 1024 * 1024);
        // a thread blocked in a native write still counts as runnable to the JVM
        assertThat(r.blockedState()).isEqualTo(Thread.State.RUNNABLE);
        // draining 20 x 16 KiB lets the writer move on
        assertThat(r.finalWritten()).isGreaterThan(r.blockedAfter());

        assertThat(log.getFirst()).startsWith("asked 65536; SO_SNDBUF ");
        assertThat(log.get(1)).startsWith("writer blocked after ")
                .endsWith("thread state RUNNABLE");
        assertThat(log).anyMatch(l -> l.contains("ESTAB"));
        assertThat(log).filteredOn(l -> l.startsWith("reader ")).hasSize(4);
    }

    @Test
    void receiverQueueHoldsTheBytesOfTheBlockedWriter() throws Exception {
        List<String> log = new ArrayList<>();

        WindowFill.run(WindowFill.BUFFER, 200, 4, log::add);

        long queued = log.stream().filter(l -> l.contains("ESTAB"))
                .map(l -> l.trim().split(" "))
                .mapToLong(f -> Long.parseLong(f[1]))   // Recv-Q is field 1 on netstat and ss
                .sum();
        assertThat(queued).isPositive();
    }
}
