package com.net.appb;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.SocketAddress;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class HttpNoDescriptorsTest {

    @Test
    void theBlockingServerGoesOnAfterAcceptHasFailed() throws Exception {
        NoDescriptors.inAChild(HttpNoDescriptorsTest.class, "blocking");
    }

    @Test
    void theSelectorServerGoesOnAfterAcceptHasFailed() throws Exception {
        NoDescriptors.inAChild(HttpNoDescriptorsTest.class, "selector");
    }

    /** The child process; it ends with an exception if the server does not go on. */
    public static void main(String[] args) throws Exception {
        if (args[0].equals("blocking")) {
            SocketHttpServer server = new SocketHttpServer(site(), 0);
            Thread.ofPlatform().daemon().start(server);
            survives(server.address());
        } else {
            NioHttpServer server = new NioHttpServer(site(), 0);
            Thread.ofPlatform().daemon().start(server);
            survives(server.address());
        }
        System.exit(0);
    }

    private static FileSite site() throws IOException {
        return new FileSite(FileSite.demoFolder());
    }

    private static void survives(SocketAddress server) throws Exception {
        try (SocketChannel first = SocketChannel.open(server)) {    // loads all the classes
            get(first);
        }
        try (SocketChannel client = SocketChannel.open()) {
            NoDescriptors.connectWithNone(client, server);
        }                                  // macOS has dropped it, Linux would keep it
        try (SocketChannel next = SocketChannel.open(server)) {
            get(next);
        }
    }

    private static void get(SocketChannel client) throws IOException {
        client.socket().setSoTimeout(5_000);
        client.socket().getOutputStream().write(
                "GET / HTTP/1.1\r\nHost: a\r\nConnection: close\r\n\r\n"
                        .getBytes(StandardCharsets.US_ASCII));
        assertThat(new String(client.socket().getInputStream().readNBytes(15),
                StandardCharsets.US_ASCII)).isEqualTo("HTTP/1.1 200 OK");
    }
}
