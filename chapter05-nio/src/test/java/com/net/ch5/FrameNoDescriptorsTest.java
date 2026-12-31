package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class FrameNoDescriptorsTest {

    @Test
    void theSelectorServerGoesOnAfterAcceptHasFailed() throws Exception {
        NoDescriptors.inAChild(FrameNoDescriptorsTest.class, "selector");
    }

    @Test
    void theVirtualThreadServerGoesOnAfterAcceptHasFailed() throws Exception {
        NoDescriptors.inAChild(FrameNoDescriptorsTest.class, "virtual");
    }

    /** The child process; it ends with an exception if the server does not go on. */
    public static void main(String[] args) throws Exception {
        if (args[0].equals("selector")) {
            FrameServer server = new FrameServer(FrameServer.Limits.DEFAULT, line -> { });
            Thread.ofPlatform().daemon().start(server);
            survives(server.address());
        } else {
            VirtualFrameServer server =
                    new VirtualFrameServer(FrameServer.Limits.DEFAULT, line -> { });
            Thread.ofPlatform().daemon().start(server);
            survives(server.address());
        }
        System.exit(0);
    }

    private static void survives(SocketAddress server) throws Exception {
        try (SocketChannel first = SocketChannel.open(server)) {    // loads all the classes
            ask(first);
        }
        try (SocketChannel client = SocketChannel.open()) {
            NoDescriptors.connectWithNone(client, server);
        }                                  // macOS has dropped it, Linux would keep it
        try (SocketChannel next = SocketChannel.open(server)) {
            ask(next);
        }
    }

    private static void ask(SocketChannel client) throws IOException {
        client.socket().setSoTimeout(5_000);
        client.write(ByteBuffer.allocate(8).putInt(4).putInt(3).flip());
        assertThat(client.socket().getInputStream().readNBytes(7)).hasSize(7);
    }
}
