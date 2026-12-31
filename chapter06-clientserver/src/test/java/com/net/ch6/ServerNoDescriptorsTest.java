package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.SocketAddress;
import java.nio.channels.SocketChannel;
import java.util.Map;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class ServerNoDescriptorsTest {

    @Test
    void theBlockingServerGoesOnAfterAcceptHasFailed() throws Exception {
        NoDescriptors.inAChild(ServerNoDescriptorsTest.class, "blocking");
    }

    @Test
    void theEventLoopServerGoesOnAfterAcceptHasFailed() throws Exception {
        NoDescriptors.inAChild(ServerNoDescriptorsTest.class, "events");
    }

    /** The child process; it ends with an exception if the server does not go on. */
    public static void main(String[] args) throws Exception {
        if (args[0].equals("blocking")) {
            var threads = Executors.newVirtualThreadPerTaskExecutor();
            survives(new SyncServer(threads, Map.of(), 10_000).address());
        } else {
            var workers = Executors.newFixedThreadPool(1);
            survives(new AsyncServer(1, workers, Map.of(), 10_000).address());
        }
        System.exit(0);
    }

    /** Both servers greet a new client with a challenge: it shows that they accepted it. */
    private static void survives(SocketAddress server) throws Exception {
        try (SocketChannel first = SocketChannel.open(server)) {    // loads all the classes
            greeted(first);
        }
        try (SocketChannel client = SocketChannel.open()) {
            NoDescriptors.connectWithNone(client, server);
        }                                  // macOS has dropped it, Linux would keep it
        try (SocketChannel next = SocketChannel.open(server)) {
            greeted(next);
        }
    }

    private static void greeted(SocketChannel client) throws IOException {
        client.socket().setSoTimeout(5_000);
        assertThat(Frame.read(client.socket().getInputStream()).type())
                .isEqualTo(Frame.CHALLENGE);
    }
}
