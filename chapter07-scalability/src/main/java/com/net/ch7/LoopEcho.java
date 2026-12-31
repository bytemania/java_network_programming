package com.net.ch7;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedSelectorException;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.concurrent.atomic.AtomicReference;

/** Sends back messages of 8 bytes, with a fixed number of event loops. */
final class LoopEcho {

    final ServerSocketChannel listener = ServerSocketChannel.open();
    private final Selector[] loops;
    private final Runnable work;                 // done once for every message
    private int next;                            // the loop for the next connection
    private volatile boolean closed;

    LoopEcho(int count, Runnable work) throws IOException {
        this.work = work;
        loops = new Selector[count];
        for (int i = 0; i < count; i++) {
            loops[i] = Selector.open();
        }
        InetAddress loopback = InetAddress.getLoopbackAddress();
        listener.bind(new InetSocketAddress(loopback, 0), 128);
        listener.configureBlocking(false);
        listener.register(loops[0], SelectionKey.OP_ACCEPT);
        for (int i = 0; i < count; i++) {
            Selector loop = loops[i];
            Thread.ofPlatform().daemon().name("echo-loop-" + i).start(() -> run(loop));
        }
    }

    private void run(Selector loop) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(1024);     // one for all
        try {
            while (true) {
                loop.select(key -> handle(key, buffer));
            }
        } catch (IOException | ClosedSelectorException e) {
            if (!closed) {
                throw new IllegalStateException(e);
            }
        }
    }

    private void handle(SelectionKey key, ByteBuffer buffer) {
        try {
            if (key.isAcceptable()) {
                accept();
            } else {
                echo((SocketChannel) key.channel(), buffer);
            }
        } catch (IOException e) {
            if (key.channel() != listener) {     // never close the listener
                close(key);                      // this connection only
            }
        }
    }

    private void accept() throws IOException {   // only the first loop does this
        SocketChannel client = listener.accept();
        if (client == null) {
            return;
        }
        try {
            client.configureBlocking(false);
            client.setOption(StandardSocketOptions.TCP_NODELAY, true);
            Selector loop = loops[Math.floorMod(next++, loops.length)];
            client.register(loop, SelectionKey.OP_READ);
            loop.wakeup();                       // so that it sees the new key
        } catch (IOException e) {
            client.close();                      // it has already gone
        }
    }

    private void echo(SocketChannel client, ByteBuffer buffer) throws IOException {
        int n = client.read(buffer.clear());
        for (int i = 0; i < n / 8; i++) {
            work.run();
        }
        client.write(buffer.flip());
        if (n < 0 || buffer.hasRemaining()) {    // gone, or it does not read
            throw new IOException("connection ended");
        }
    }

    private static void close(SelectionKey key) {
        try {
            key.channel().close();
        } catch (IOException e) {
            // it is gone either way
        }
    }

    /** Not in the book: stops the loops and closes the listener and all connections. */
    void close() throws IOException {
        if (closed) {
            return;                              // a second close does nothing
        }
        closed = true;
        listener.close();
        for (Selector loop : loops) {
            for (SelectionKey key : loop.keys()) {
                close(key);
            }
            loop.close();
        }
    }

    /** Four clients, one message each, on a server with two loops: the loops take turns. */
    static void main() throws Exception {
        AtomicReference<String> loop = new AtomicReference<>();
        LoopEcho server = new LoopEcho(2, () -> loop.set(Thread.currentThread().getName()));
        int port = ((InetSocketAddress) server.listener.getLocalAddress()).getPort();
        IO.println("2 loops, server on port " + port);
        for (int i = 1; i <= 4; i++) {
            try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
                s.setTcpNoDelay(true);
                long planned = System.nanoTime();     // the message is its own stopwatch
                s.getOutputStream().write(ByteBuffer.allocate(8).putLong(planned).array());
                long back = new DataInputStream(s.getInputStream()).readLong();
                IO.println("  connection %d: served by %s, answered after %d us (echo %s)".formatted(
                        i, loop.get(), (System.nanoTime() - back) / 1_000,
                        back == planned ? "equal" : "WRONG"));
            }
        }
        server.close();
    }
}
