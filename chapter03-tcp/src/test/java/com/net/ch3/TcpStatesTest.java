package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import org.junit.jupiter.api.Test;

class TcpStatesTest {

    @Test
    void filterKeepsOnlyLinesOfThePortAndSqueezesWhiteSpace() {
        List<String> lines = List.of(
                "tcp4       0      0  127.0.0.1.58118        *.*                    LISTEN",
                "tcp4       0      0  127.0.0.1.58119        127.0.0.1.58118        TIME_WAIT",
                "tcp4       0      0  127.0.0.1.5811         *.*                    LISTEN",
                "tcp4       0      0  127.0.0.1.9999         *.*                    LISTEN");

        assertThat(TcpStates.filter(lines, 58118, true)).containsExactly(
                "tcp4 0 0 127.0.0.1.58118 *.* LISTEN",
                "tcp4 0 0 127.0.0.1.58119 127.0.0.1.58118 TIME_WAIT");
    }

    @Test
    void filterUsesColonSeparatedPortsOnLinux() {
        List<String> lines = List.of(
                "LISTEN 0 50 127.0.0.1:7071 0.0.0.0:*",
                "LISTEN 0 50 127.0.0.1:70710 0.0.0.0:*");

        assertThat(TcpStates.filter(lines, 7071, false))
                .containsExactly("LISTEN 0 50 127.0.0.1:7071 0.0.0.0:*");
    }

    @Test
    void kernelReportsListenEstablishedAndHalfClosedStates() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback)) {
            int port = listener.getLocalPort();
            assertThat(TcpStates.states(port)).anyMatch(l -> l.endsWith("LISTEN"));

            try (Socket client = new Socket()) {
                client.connect(new InetSocketAddress(loopback, port), 2_000);
                try (Socket server = listener.accept()) {
                    assertThat(TcpStates.states(port))
                            .filteredOn(l -> l.endsWith("ESTAB") || l.endsWith("ESTABLISHED"))
                            .hasSize(2);

                    client.shutdownOutput();
                    assertThat(server.getInputStream().readAllBytes()).isEmpty();
                    Thread.sleep(100);
                    List<String> half = TcpStates.states(port);
                    assertThat(half).anyMatch(l -> l.endsWith("CLOSE_WAIT")
                            || l.contains("CLOSE-WAIT"));
                    assertThat(half).anyMatch(l -> l.endsWith("FIN_WAIT_2")
                            || l.contains("FIN-WAIT-2"));
                }
            }
        }
    }
}
