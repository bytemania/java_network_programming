package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.StandardSocketOptions;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class HeartbeatServerTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    /** Starts a server that handles one connection with the given timeout. */
    private static ServerSocket start(int timeoutMs) throws Exception {
        ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
        Thread.ofVirtual().start(() -> {
            try {
                HeartbeatServer.serve(listener.accept(), timeoutMs);
            } catch (Exception ignored) {
                // the test closed the listener
            }
        });
        return listener;
    }

    private static Socket connect(ServerSocket listener) throws Exception {
        Socket s = new Socket();
        s.connect(new InetSocketAddress(LOOPBACK, listener.getLocalPort()), 2_000);
        s.setSoTimeout(3_000);
        return s;
    }

    private static void send(Socket s, String line) throws Exception {
        OutputStream out = s.getOutputStream();
        out.write((line + "\n").getBytes(StandardCharsets.US_ASCII));
    }

    private static BufferedReader reader(Socket s) throws Exception {
        return new BufferedReader(new InputStreamReader(s.getInputStream(),
                StandardCharsets.US_ASCII));
    }

    @Test
    void answersRequestsPingsAndBye() throws Exception {
        try (ServerSocket listener = start(2_000); Socket s = connect(listener)) {
            BufferedReader in = reader(s);

            send(s, "HELLO 1");
            assertThat(in.readLine()).isEqualTo("ECHO HELLO 1");
            send(s, "PING");
            assertThat(in.readLine()).isEqualTo("PONG");
            send(s, "BYE");
            assertThat(in.readLine()).isEqualTo("BYE");
            assertThat(in.readLine()).isNull();            // the server closed
        }
    }

    @Test
    void closesAConnectionThatSendsNothing() throws Exception {
        try (ServerSocket listener = start(300); Socket s = connect(listener)) {
            long start = System.nanoTime();

            assertThat(reader(s).readLine()).isNull();     // closed by the server
            long ms = (System.nanoTime() - start) / 1_000_000;
            assertThat(ms).isBetween(250L, 2_000L);
        }
    }

    @Test
    void pingsKeepAnIdleConnectionOpenPastTheTimeout() throws Exception {
        try (ServerSocket listener = start(400); Socket s = connect(listener)) {
            BufferedReader in = reader(s);

            for (int i = 0; i < 4; i++) {                  // 4 x 200 ms > 400 ms
                Thread.sleep(200);
                send(s, "PING");
                assertThat(in.readLine()).isEqualTo("PONG");
            }
        }
    }

    @Test
    void enablesKeepAliveAsABackstop() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
                Socket client = new Socket()) {
            client.connect(new InetSocketAddress(LOOPBACK, listener.getLocalPort()), 2_000);
            try (Socket server = listener.accept()) {
                HeartbeatServer.configureKeepAlive(server);

                assertThat(server.getOption(StandardSocketOptions.SO_KEEPALIVE)).isTrue();
            }
        }
    }
}
