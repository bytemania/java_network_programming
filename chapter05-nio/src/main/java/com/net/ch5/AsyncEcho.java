package com.net.ch5;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.channels.AsynchronousChannelGroup;
import java.nio.channels.AsynchronousServerSocketChannel;
import java.nio.channels.AsynchronousSocketChannel;
import java.nio.channels.CompletionHandler;
import java.nio.channels.ReadPendingException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** An echo server with completion handlers and a timeout on every operation. */
public class AsyncEcho {

    static final long TIMEOUT_MILLIS = 500;

    /** Accepts one connection, and asks for the next one first. */
    static final class Acceptor
            implements CompletionHandler<AsynchronousSocketChannel, Void> {
        final AsynchronousServerSocketChannel listener;
        final Consumer<String> log;

        Acceptor(AsynchronousServerSocketChannel listener, Consumer<String> log) {
            this.listener = listener;
            this.log = log;
        }

        @Override
        public void completed(AsynchronousSocketChannel ch, Void none) {
            listener.accept(null, this);
            new Echo(ch, log).read();
        }

        @Override
        public void failed(Throwable e, Void none) {
            log.accept("accept: " + e.getClass().getSimpleName());
        }
    }

    /** One connection: read, write until the buffer is empty, read again. */
    static final class Echo implements CompletionHandler<Integer, Boolean> {
        final AsynchronousSocketChannel ch;
        final Consumer<String> log;
        final ByteBuffer buf = ByteBuffer.allocateDirect(8 * 1024);

        Echo(AsynchronousSocketChannel ch, Consumer<String> log) {
            this.ch = ch;
            this.log = log;
        }

        void read() {
            ch.read(buf.clear(), TIMEOUT_MILLIS, TimeUnit.MILLISECONDS, true, this);
        }

        @Override
        public void completed(Integer n, Boolean reading) {
            if (reading) {
                log.accept(Thread.currentThread().getName() + ": read " + n);
                if (n < 0) {
                    close();
                    return;
                }
                buf.flip();
            }
            if (buf.hasRemaining()) {            // new data, or a partial write
                ch.write(buf, TIMEOUT_MILLIS, TimeUnit.MILLISECONDS, false, this);
            } else {
                read();
            }
        }

        @Override
        public void failed(Throwable e, Boolean reading) {
            log.accept((reading ? "read: " : "write: ") + e.getClass().getSimpleName());
            try {
                ch.read(ByteBuffer.allocate(1));
            } catch (RuntimeException unusable) {
                log.accept("next read: " + unusable.getMessage());
            }
            close();
        }

        void close() {
            try {
                ch.close();
            } catch (IOException e) {
                // nothing is left to do
            }
        }
    }

    /** A running server: its group of two threads, its listener and its address. */
    record Server(AsynchronousChannelGroup group, AsynchronousServerSocketChannel listener,
            InetSocketAddress address) { }

    /** What the demo saw. The server's lines are in {@code lines}, in the order they came. */
    record Findings(List<String> lines, List<String> echoed, int silentClientRead,
            String twoReadsAtOnce, boolean terminated) { }

    static Server start(Consumer<String> log) throws IOException {
        AsynchronousChannelGroup group = AsynchronousChannelGroup
                .withFixedThreadPool(2, Executors.defaultThreadFactory());
        AsynchronousServerSocketChannel listener =
                AsynchronousServerSocketChannel.open(group)
                    .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        listener.accept(null, new Acceptor(listener, log));
        return new Server(group, listener, (InetSocketAddress) listener.getLocalAddress());
    }

    static void main() throws Exception {
        run(IO::println);
    }

    static Findings run(Consumer<String> log) throws Exception {
        List<String> lines = new java.util.concurrent.CopyOnWriteArrayList<>();
        Consumer<String> both = line -> {
            lines.add(line);
            log.accept(line);
        };
        Server server = start(both);
        InetSocketAddress address = server.address();
        List<String> echoed = new ArrayList<>();
        int silentRead;

        try (Socket s = new Socket(address.getAddress(), address.getPort())) {
            for (String word : new String[] {"one", "three"}) {
                s.getOutputStream().write(word.getBytes());
                String back = new String(s.getInputStream().readNBytes(word.length()));
                echoed.add(back);
                both.accept("client: " + back);
            }
            silentRead = s.getInputStream().read();
            both.accept("silent client: read " + silentRead);
        }
        String twoReads = null;
        try (AsynchronousSocketChannel ch = AsynchronousSocketChannel.open(server.group())) {
            ch.connect(address).get();           // the Future style
            ch.read(ByteBuffer.allocate(8));     // nothing will arrive
            ch.read(ByteBuffer.allocate(8));
        } catch (ReadPendingException e) {
            twoReads = e.toString();
            both.accept("two reads at once: " + e);
        }
        Thread.sleep(100);
        server.group().shutdownNow();
        boolean terminated = server.group().awaitTermination(1, TimeUnit.SECONDS);
        both.accept("group terminated: " + terminated);
        return new Findings(List.copyOf(lines), echoed, silentRead, twoReads, terminated);
    }
}
