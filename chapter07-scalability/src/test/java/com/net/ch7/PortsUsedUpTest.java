package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.ServerSocket;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

@Timeout(90)
class PortsUsedUpTest {

    @Test
    void everyPortReachesANewServer() throws IOException {
        assertThat(PortsUsedUp.connectFromEachPort(PortsUsedUp.server()))
                .isEqualTo("100 connected");
    }

    @Test
    void theReasonIsReportedWhenNothingListens() throws IOException {
        int port;
        try (var free = new ServerSocket(0, 1, PortsUsedUp.LOOPBACK)) {
            port = free.getLocalPort();
        }
        assertThat(PortsUsedUp.connectFromEachPort(port))
                .startsWith("0 connected, Connection refused");
    }

    @Test
    @EnabledOnOs(OS.MAC)                 // Linux may use a port again much earlier
    void thePortsAreBlockedForOneServerOnlyAndComeBack() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            PortsUsedUp.main();
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(4);
        assertThat(lines.get(0)).isEqualTo("server A:             100 connected");
        assertThat(lines.get(1))
                .isEqualTo("server A again:       0 connected, Address already in use");
        assertThat(lines.get(2)).isEqualTo("server B, same ports: 100 connected");
        assertThat(lines.get(3)).matches("server A after \\d+ s: +[1-9]\\d* connected.*");
    }
}
