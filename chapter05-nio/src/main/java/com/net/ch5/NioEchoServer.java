package com.net.ch5;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedSelectorException;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/** An echo server for any number of connections, on one thread. */
public class NioEchoServer implements Runnable, AutoCloseable {

    /** The state of one connection. The buffer stays in write mode. */
    static final class Echo {
        final ByteBuffer buf = ByteBuffer.allocate(8 * 1024);
        boolean ended;
    }

    /** What a load run measured. */
    record Result(int clients, int correct, long millis, int peak, int open,
            long selects, long events, String loopThread) { }

    final Selector selector = Selector.open();
    final ServerSocketChannel listener = ServerSocketChannel.open();
    // written by the loop thread only, read by whoever reports them
    volatile int open;
    volatile int peak;
    volatile long selects;
    volatile long events;

    NioEchoServer() throws IOException {
        this(InetAddress.getLoopbackAddress(), 0);
    }

    NioEchoServer(InetAddress address, int port) throws IOException {
        listener.bind(new InetSocketAddress(address, port), 128);
        listener.configureBlocking(false);
        listener.register(selector, SelectionKey.OP_ACCEPT);
    }

    SocketAddress address() throws IOException {
        return listener.getLocalAddress();
    }

    @Override
    public void run() {
        try {
            while (selector.isOpen()) {
                selector.select(this::handle);
                selects++;
            }
        } catch (ClosedSelectorException _) {
            // close() was called from another thread: the loop ends
        } catch (IOException e) {
            throw new IllegalStateException("the selector failed", e);
        }
    }

    /** Stops the loop and closes the listener; open connections are closed with the selector. */
    @Override
    public void close() throws IOException {
        selector.close();
        listener.close();
    }

    void handle(SelectionKey key) {
        events++;
        try {
            if (key.isAcceptable()) {
                accept();
            } else {
                echo(key);
            }
        } catch (IOException e) {
            if (key.channel() != listener) {     // never close the listener
                close(key);                      // this connection only
            }
        }
    }

    void accept() throws IOException {
        SocketChannel ch;
        while ((ch = listener.accept()) != null) {
            ch.configureBlocking(false);
            ch.register(selector, SelectionKey.OP_READ, new Echo());
            peak = Math.max(peak, ++open);
        }
    }

    void echo(SelectionKey key) throws IOException {
        SocketChannel ch = (SocketChannel) key.channel();
        Echo e = (Echo) key.attachment();
        if (key.isReadable()) {
            e.ended = ch.read(e.buf) < 0;
        }
        e.buf.flip();
        ch.write(e.buf);                         // as much as the kernel takes
        e.buf.compact();                         // 0..position waits to be sent
        int ops = (!e.ended && e.buf.hasRemaining() ? SelectionKey.OP_READ : 0)
                | (e.buf.position() > 0 ? SelectionKey.OP_WRITE : 0);
        if (ops == 0) {                          // ended, and everything is sent
            close(key);
        } else {
            key.interestOps(ops);
        }
    }

    void close(SelectionKey key) {
        try {
            key.channel().close();               // also cancels the key
        } catch (IOException e) {
            // nothing is left to do for this connection
        }
        open--;
    }

    /** Usage: [clients [bytesPerClient]], defaults 1000 and 100000. */
    static void main(String[] args) throws Exception {
        int clients = args.length > 0 ? Integer.parseInt(args[0]) : 1_000;
        int bytes = args.length > 1 ? Integer.parseInt(args[1]) : 100_000;
        run(clients, bytes, IO::println);
    }

    static Result run(int clients, int bytes, Consumer<String> log) throws Exception {
        try (NioEchoServer server = new NioEchoServer()) {
            SocketAddress address = server.address();
            Thread loop = Thread.ofPlatform().daemon().name("loop").start(server);
            AtomicInteger correct = new AtomicInteger();
            long start = System.nanoTime();
            try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < clients; i++) {
                    int seed = i;
                    pool.submit(() -> {
                        if (client(address, seed, bytes)) {
                            correct.incrementAndGet();
                        }
                        return null;
                    });
                }
            }
            long millis = (System.nanoTime() - start) / 1_000_000;
            log.accept("%d of %d clients got %,d bytes back in %d ms"
                    .formatted(correct.get(), clients, bytes, millis));
            Thread.sleep(100);
            log.accept("server: 1 thread (%s), peak %d connections, %d open now"
                    .formatted(loop.getName(), server.peak, server.open));
            log.accept("%,d selects returned %,d events".formatted(server.selects, server.events));
            return new Result(clients, correct.get(), millis, server.peak, server.open,
                    server.selects, server.events, loop.getName());
        }
    }

    /** Sends and receives at the same time, as a slow echo must be read. */
    static boolean client(SocketAddress address, int seed, int bytes) throws Exception {
        byte[] data = new byte[bytes];
        new Random(seed).nextBytes(data);
        try (Socket s = new Socket()) {
            s.connect(address);
            Thread.ofVirtual().start(() -> {
                try {
                    s.getOutputStream().write(data);
                    s.shutdownOutput();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
            return Arrays.equals(data, s.getInputStream().readAllBytes());
        }
    }
}
