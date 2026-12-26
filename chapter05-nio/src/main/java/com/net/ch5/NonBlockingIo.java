package com.net.ch5;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.IllegalBlockingModeException;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.function.Consumer;

/** What accept, read and write return when they cannot do their work now. */
public class NonBlockingIo {

    /** What the run observed; the fields mirror the lines of the book's output. */
    record Findings(
            SocketChannel acceptEmpty,
            boolean acceptedBlocking,
            String registerWhileBlocking,
            int readNothing,
            int readBytes,
            int readFullBuffer,
            int bufferSize,
            int firstWrite,
            int secondWrite,
            String peerClosed,
            int endOfStream,
            Interrupted interrupted) {}

    /** Outcome of interrupting a thread blocked on a channel. */
    record Interrupted(String exception, boolean serverOpen, boolean clientOpen) {}

    static void main() throws Exception {
        run(IO::println);
    }

    static Findings run(Consumer<String> log) throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(loopback, 0));
                Selector selector = Selector.open()) {
            listener.configureBlocking(false);
            SocketChannel acceptEmpty = listener.accept();
            log.accept("accept, nobody connects:   " + acceptEmpty);

            SocketChannel client = SocketChannel.open(listener.getLocalAddress());
            SocketChannel server = acceptNow(listener);
            boolean acceptedBlocking = server.isBlocking();
            log.accept("accepted channel blocking: " + acceptedBlocking);
            String registerWhileBlocking = null;
            try {
                server.register(selector, SelectionKey.OP_READ);
            } catch (IllegalBlockingModeException e) {
                registerWhileBlocking = e.toString();
                log.accept("register while blocking:   " + e);
            }
            server.configureBlocking(false);

            ByteBuffer in = ByteBuffer.allocate(1024);
            int readNothing = server.read(in);
            log.accept("read, nothing has arrived: " + readNothing);
            client.write(ByteBuffer.wrap("hello".getBytes()));
            Thread.sleep(50);
            int readBytes = server.read(in);
            log.accept("read, 5 bytes arrived:     " + readBytes);
            in.position(in.limit());
            int readFullBuffer = server.read(in);
            log.accept("read, buffer is full:      " + readFullBuffer);

            ByteBuffer out = ByteBuffer.allocateDirect(4 << 20);
            int first = server.write(out);
            int second = writeUntilZero(server, out);
            log.accept("write of %,d bytes:   %,d, then %d".formatted(
                    out.capacity(), first, second));

            client.close();                      // unread data: sends a reset
            Thread.sleep(50);
            in.clear();
            String peerClosed;
            try {
                peerClosed = "read, peer closed:         " + server.read(in);
            } catch (IOException e) {
                peerClosed = "read, peer reset:          " + e;
            }
            log.accept(peerClosed);
            server.close();

            SocketChannel polite = SocketChannel.open(listener.getLocalAddress());
            SocketChannel other = acceptNow(listener);
            other.configureBlocking(false);
            polite.close();                      // nothing unread: sends a FIN
            Thread.sleep(50);
            int endOfStream = other.read(in);
            log.accept("read, end of stream:       " + endOfStream);
            other.close();

            Interrupted interrupted = interruptCloses(listener, log);
            return new Findings(acceptEmpty, acceptedBlocking, registerWhileBlocking,
                    readNothing, readBytes, readFullBuffer, in.capacity(),
                    first, second, peerClosed, endOfStream, interrupted);
        }
    }

    static int writeUntilZero(SocketChannel channel, ByteBuffer out)
            throws IOException {
        int n = 1;
        while (n > 0) {                          // the kernel may still grow buffers
            n = channel.write(out);
        }
        return n;
    }

    static SocketChannel acceptNow(ServerSocketChannel listener) throws Exception {
        SocketChannel accepted;
        while ((accepted = listener.accept()) == null) {
            Thread.sleep(1);
        }
        return accepted;
    }

    /** Interrupting a thread that is blocked on a channel closes the channel. */
    static Interrupted interruptCloses(ServerSocketChannel listener,
            Consumer<String> log) throws Exception {
        try (SocketChannel client = SocketChannel.open(listener.getLocalAddress());
                SocketChannel server = acceptNow(listener)) {
            String[] seen = {"none"};
            Thread reader = Thread.ofPlatform().start(() -> {
                try {
                    server.read(ByteBuffer.allocate(16));
                } catch (IOException e) {
                    seen[0] = e.toString();
                    log.accept("interrupted blocking read: " + e);
                }
            });
            Thread.sleep(100);
            reader.interrupt();
            reader.join();
            log.accept("channel open afterwards:   " + server.isOpen()
                    + ", client: " + client.isOpen());
            return new Interrupted(seen[0], server.isOpen(), client.isOpen());
        }
    }
}
