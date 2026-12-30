package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(20)
class SickServerTest {

    @Test
    void answersEachByteWithTheSameByte() throws IOException {
        try (SickServer server = new SickServer(0);
             Socket client = connect(server)) {
            for (int b : new int[] {7, 0, 255}) {
                client.getOutputStream().write(b);
                assertThat(client.getInputStream().read()).isEqualTo(b);
            }
        }
    }

    @Test
    void fourSilentClientsStopAServerWithoutReadTimeout() throws IOException {
        try (SickServer server = new SickServer(0)) {
            List<Socket> silent = fourClients(server);
            try (Socket good = connect(server)) {
                good.setSoTimeout(1_000);
                good.getOutputStream().write(7);
                assertThatThrownBy(() -> good.getInputStream().read())
                        .isInstanceOf(SocketTimeoutException.class);

                silent.getFirst().close();       // one worker is free again
                good.setSoTimeout(5_000);
                assertThat(good.getInputStream().read()).isEqualTo(7);
            } finally {
                close(silent);
            }
        }
    }

    @Test
    void aReadTimeoutGivesTheWorkersBack() throws IOException {
        try (SickServer server = new SickServer(500)) {
            List<Socket> silent = fourClients(server);
            try (Socket good = connect(server)) {
                good.setSoTimeout(5_000);
                good.getOutputStream().write(7);
                assertThat(good.getInputStream().read()).isEqualTo(7);
            } finally {
                close(silent);
            }
        }
    }

    private static Socket connect(SickServer server) throws IOException {
        return new Socket(InetAddress.getLoopbackAddress(), server.listener.getLocalPort());
    }

    private static List<Socket> fourClients(SickServer server) throws IOException {
        List<Socket> clients = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            clients.add(connect(server));
        }
        return clients;
    }

    private static void close(List<Socket> clients) throws IOException {
        for (Socket client : clients) {
            client.close();
        }
    }
}
