package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class FrameClientsTest {

    @Test
    void honestClientsAreServedWhileTheHostileOnesAreRemoved() throws Exception {
        // shortened deadlines: the hostile clients' own timings (500 ms, 10 ms) stay as in the book
        FrameServer.Limits fast = new FrameServer.Limits(TimeUnit.MILLISECONDS.toNanos(1_000),
                TimeUnit.MILLISECONDS.toNanos(1_500), TimeUnit.MILLISECONDS.toNanos(2_000), 1_000);
        List<String> serverLog = new CopyOnWriteArrayList<>();
        List<String> clientLog = new ArrayList<>();
        try (FrameServer server = new FrameServer(fast, serverLog::add)) {
            Thread.ofPlatform().daemon().start(server);
            FrameClients.Result r = FrameClients.run(server, 40, 25, clientLog::add);

            assertThat(r.honestClients()).isEqualTo(40);
            assertThat(r.connectionsLeft()).isZero();
            assertThat(server.requests).isGreaterThanOrEqualTo(40L * 25);
        }
        assertThat(clientLog).hasSize(2);
        assertThat(clientLog.getFirst()).startsWith("honest: 40 clients, 25 answers each, all correct");
        assertThat(clientLog.getLast()).isEqualTo("connections left: 0");

        // every hostile client was named by the server, and nobody honest was
        assertThat(serverLog).anyMatch(l -> l.contains("request length 2147483647"));
        assertThat(serverLog).anyMatch(l -> l.contains("frame deadline"));
        assertThat(serverLog).anyMatch(l -> l.contains("write deadline"));
        assertThat(serverLog).anyMatch(l -> l.contains("idle"));
        assertThat(serverLog).noneMatch(l -> l.contains("wrong"));
    }

    @Test
    void requestEncodesLengthFourAndTheNumber() {
        assertThat(FrameClients.request(258))
                .containsExactly(0, 0, 0, 4, 0, 0, 1, 2);
    }
}
