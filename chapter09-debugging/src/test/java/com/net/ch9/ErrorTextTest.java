package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

import org.junit.jupiter.api.Test;

class ErrorTextTest {

    private final InetAddress loopback = InetAddress.getLoopbackAddress();

    @Test
    void theExceptionSaysWhatWasTriedAndKeepsTheCause() throws IOException {
        int port;
        try (ServerSocket closed = new ServerSocket(0, 1, loopback)) {
            port = closed.getLocalPort();
        }
        InetSocketAddress nobody = new InetSocketAddress(loopback, port);

        assertThatThrownBy(() -> ErrorText.connect("order service", nobody, 1_000))
                .isInstanceOf(IOException.class)
                .hasMessageStartingWith("no connection to the order service at " + nobody)
                .hasMessageEndingWith(" of 1000 ms")
                .hasCauseInstanceOf(ConnectException.class);
    }

    @Test
    void aListeningServerGivesAConnectedSocket() throws IOException {
        try (ServerSocket listener = new ServerSocket(0, 1, loopback);
             Socket socket = ErrorText.connect("echo",
                     new InetSocketAddress(loopback, listener.getLocalPort()), 1_000)) {
            assertThat(socket.isConnected()).isTrue();
        }
    }
}
