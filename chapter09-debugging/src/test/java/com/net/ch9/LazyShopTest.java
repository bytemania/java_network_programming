package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.BufferedReader;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class LazyShopTest {

    private final InetAddress loopback = InetAddress.getLoopbackAddress();

    /** The server never ends by itself, so it runs in a process of its own. */
    @Test
    @Timeout(30)
    void itAcceptsButNeitherAnswersNorCloses() throws Exception {
        int port;
        try (ServerSocket free = new ServerSocket(0, 1, loopback)) {
            port = free.getLocalPort();
        }
        Process server = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"),
                LazyShop.class.getName(), Integer.toString(port))
                .redirectErrorStream(true)
                .start();
        try (BufferedReader output = server.inputReader()) {
            assertThat(output.readLine()).isEqualTo("process " + server.pid());

            try (Socket client = new Socket(loopback, port)) {
                client.getOutputStream().write(new byte[1_000]);
                client.shutdownOutput();             // the client is done
                client.setSoTimeout(500);

                // No byte comes back, and no end of stream either
                assertThatThrownBy(() -> readOne(client))
                        .isInstanceOf(SocketTimeoutException.class);
            }
        } finally {
            server.destroy();
            assertThat(server.waitFor(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    private static int readOne(Socket socket) throws IOException {
        return socket.getInputStream().read();
    }
}
