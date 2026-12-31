package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class FaultProxyEndTest {

    @Test
    void passesTheEndOnAndStillBringsTheAnswerBack() throws IOException {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket target = new ServerSocket(0, 50, loopback);
                FaultProxy proxy = new FaultProxy(target.getLocalPort(),
                        FaultProxy.Fault.NONE);
                Socket client = new Socket(loopback, proxy.port());
                Socket server = target.accept()) {
            client.setSoTimeout(5_000);
            server.setSoTimeout(5_000);
            client.getOutputStream().write('q');
            client.shutdownOutput();

            assertThat(server.getInputStream().readAllBytes()).containsExactly('q');
            server.getOutputStream().write('a');
            server.shutdownOutput();
            assertThat(client.getInputStream().readAllBytes()).containsExactly('a');
        }
    }
}
