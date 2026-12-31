package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class BalancerBreakTest {

    /** The server is silent, so only the balancer can tell it that the client is gone. */
    @Test
    void aClientThatBreaksOffEndsTheConnectionToTheServerToo() throws IOException {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket backend = new ServerSocket(0, 50, loopback)) {
            Balancer balancer = new Balancer(false,
                    List.of(new Balancer.Backend(backend.getLocalPort())));
            Socket client = new Socket(loopback, balancer.listener.getLocalPort());
            try (client; Socket server = backend.accept()) {
                server.setSoTimeout(5_000);
                client.getOutputStream().write('x');
                assertThat(server.getInputStream().read()).isEqualTo('x');

                client.setSoLinger(true, 0);                 // close with a reset
                client.close();

                assertThat(server.getInputStream().read()).isEqualTo(-1);
            } finally {
                balancer.listener.close();
            }
        }
    }
}
