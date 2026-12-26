package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;

import com.net.ch5.ConnectMany.Attempt;
import com.net.ch5.ConnectMany.Outcome;
import com.net.ch5.ConnectMany.Status;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConnectManyTest {

    @Test
    void everyAttemptGetsAnOutcome() throws Exception {
        List<String> lines = new ArrayList<>();
        List<Outcome> outcomes = ConnectMany.run(500, lines::add);

        assertThat(outcomes).hasSize(4);
        assertThat(lines).anyMatch(l -> l.startsWith("open port") && l.contains("connect returned"));
        assertThat(outcomes).filteredOn(o -> o.attempt().name().equals("open port"))
                .hasSize(2)
                .allMatch(o -> o.status() == Status.CONNECTED || o.status() == Status.IMMEDIATE);
        assertThat(outcomes).filteredOn(o -> o.attempt().name().equals("closed port"))
                .singleElement()
                .satisfies(o -> assertThat(o.status()).isEqualTo(Status.FAILED));
    }

    @Test
    void closedPortIsRefusedWithAMessage() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        int port;
        try (ServerSocket s = new ServerSocket(0, 1, loopback)) {
            port = s.getLocalPort();
        }
        Attempt a = new Attempt("closed", new InetSocketAddress(loopback, port));
        List<Outcome> outcomes = ConnectMany.connectAll(List.of(a), 500, _ -> { });
        assertThat(outcomes).singleElement().satisfies(o -> {
            assertThat(o.status()).isEqualTo(Status.FAILED);
            assertThat(o.detail()).containsIgnoringCase("refused");
        });
    }

    @Test
    void returnsEarlyWhenAllAreSettled() throws Exception {
        try (ServerSocket open = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            Attempt a = new Attempt("open", ConnectMany.address(open));
            long t0 = System.nanoTime();
            List<Outcome> outcomes = ConnectMany.connectAll(List.of(a, a, a), 10_000, _ -> { });
            long ms = (System.nanoTime() - t0) / 1_000_000;
            assertThat(outcomes).hasSize(3);
            assertThat(ms).isLessThan(5_000);
        }
    }
}
