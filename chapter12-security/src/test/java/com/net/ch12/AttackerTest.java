package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class AttackerTest {

    private static final byte[] ONE = Frames.wrap(new byte[] {1});
    private static final byte[] TWO = Frames.wrap(new byte[] {2});

    private interface Ends {
        void use(Socket client, DataInputStream atServer, Socket server,
                DataInputStream atClient) throws IOException;
    }

    /** A client and a server with the attacker between them. */
    private static void between(Attacker.Rule rule, Ends ends) throws IOException {
        try (ServerSocket target = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
                Attacker attacker = new Attacker(target.getLocalPort(), rule);
                Socket client = new Socket(InetAddress.getLoopbackAddress(),
                        attacker.listener.getLocalPort());
                Socket server = target.accept()) {
            client.setSoTimeout(5_000);
            server.setSoTimeout(5_000);
            ends.use(client, new DataInputStream(server.getInputStream()), server,
                    new DataInputStream(client.getInputStream()));
        }
    }

    @Test
    void theRuleSeesTheDirectionAndTheNumberOfEachFrame() throws IOException {
        StringBuffer seen = new StringBuffer();
        between((toServer, number, frame) -> {
            seen.append(toServer ? '>' : '<').append(number).append(' ');
            return List.of(frame);
        }, (client, atServer, server, atClient) -> {
            client.getOutputStream().write(ONE);
            assertThat(Frames.read(atServer)).isEqualTo(ONE);
            client.getOutputStream().write(TWO);
            assertThat(Frames.read(atServer)).isEqualTo(TWO);
            server.getOutputStream().write(ONE);
            assertThat(Frames.read(atClient)).isEqualTo(ONE);
        });

        assertThat(seen.toString()).isEqualTo(">1 >2 <1 ");
    }

    @Test
    void theRuleCanRemoveAndRepeatFrames() throws IOException {
        between((toServer, number, frame) -> number == 1 ? List.of() : List.of(frame, frame),
                (client, atServer, server, atClient) -> {
                    client.getOutputStream().write(ONE);
                    client.getOutputStream().write(TWO);

                    assertThat(Frames.read(atServer)).isEqualTo(TWO);
                    assertThat(Frames.read(atServer)).isEqualTo(TWO);
                });
    }

    @Test
    void nullCutsBothSides() throws IOException {
        between((toServer, number, frame) -> null,
                (client, atServer, server, atClient) -> {
                    client.getOutputStream().write(ONE);

                    assertThat(atServer.read()).isEqualTo(-1);
                    assertThat(atClient.read()).isEqualTo(-1);
                });
    }
}
