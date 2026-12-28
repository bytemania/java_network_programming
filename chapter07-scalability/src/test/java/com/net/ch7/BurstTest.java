package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

@Timeout(60)
class BurstTest {

    private static List<String> run(int millisPerClient, int clients) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            Burst.burst("test", millisPerClient, clients);
        } finally {
            System.setOut(console);
        }
        return bytes.toString().lines().toList();
    }

    @Test
    void aFewClientsAllConnectAtOnce() throws Exception {
        assertThat(run(0, 50))
                .containsExactly("test", "  connected after about 0 s      50 clients");
    }

    @Test
    void everyClientIsCountedOnce() throws Exception {
        List<String> lines = run(2, 200);
        int total = lines.stream().skip(1)
                .map(line -> line.strip().split(" +"))
                .mapToInt(words -> Integer.parseInt(words[words.length - 2]))
                .sum();
        assertThat(total).isEqualTo(200);
    }

    @Test
    @EnabledOnOs(OS.MAC)                             // the queue has 128 places here
    void whenTheQueueIsFullSomeClientsHaveToTryAgain() throws Exception {
        assertThat(run(2, 400))
                .anyMatch(line -> line.startsWith("  connected after about 1 s"));
    }

    @Test
    void connectSaysFailedWhenNothingListens() throws IOException {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        int port;
        try (ServerSocket free = new ServerSocket(0, 1, loopback)) {
            port = free.getLocalPort();
        }
        assertThat(Burst.connect(new InetSocketAddress(loopback, port)))
                .isEqualTo("failed after about 0 s");
    }
}
