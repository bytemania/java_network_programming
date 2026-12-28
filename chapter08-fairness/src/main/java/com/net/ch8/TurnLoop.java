package com.net.ch8;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.zip.CRC32;

/** An event loop that reads from each connection once, or until it is empty. */
final class TurnLoop {

    final ServerSocketChannel listener = ServerSocketChannel.open();
    private final Selector selector = Selector.open();
    private final ByteBuffer buffer = ByteBuffer.allocateDirect(64 * 1024);
    private final CRC32 checksum = new CRC32();
    private final boolean untilEmpty;

    TurnLoop(boolean untilEmpty) throws IOException {
        this.untilEmpty = untilEmpty;
        listener.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        listener.configureBlocking(false);
        listener.register(selector, SelectionKey.OP_ACCEPT);
        Thread.ofPlatform().daemon().start(this::run);
    }

    private void run() {
        try {
            while (true) {
                selector.select(this::handle);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void handle(SelectionKey key) {
        try {
            if (key.isAcceptable()) {
                SocketChannel client = listener.accept();
                client.configureBlocking(false);
                client.register(selector, SelectionKey.OP_READ);
                return;
            }
            SocketChannel client = (SocketChannel) key.channel();
            int n;
            do {
                n = client.read(buffer.clear());
                if (n > 0) {
                    answer(client, n);
                }
            } while (untilEmpty && n > 0);
            if (n < 0) {
                client.close();
            }
        } catch (IOException e) {
            if (key.channel() instanceof SocketChannel broken) {
                close(broken);
            }
        }
    }

    private static void close(SocketChannel client) {
        try {
            client.close();                      // also cancels its key
        } catch (IOException e) {
            // it is gone either way
        }
    }

    /** Computes a checksum. A block that ends with '?' gets one byte back. */
    private void answer(SocketChannel client, int n) throws IOException {
        checksum.update(buffer.flip());
        if (buffer.get(n - 1) == '?') {
            client.write(ByteBuffer.wrap(new byte[] {'!'}));
        }
    }
}
