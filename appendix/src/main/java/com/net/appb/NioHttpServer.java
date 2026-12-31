package com.net.appb;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedSelectorException;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** The same HTTP/1.1 server with one selector and one thread. */
public class NioHttpServer implements Runnable, AutoCloseable {

    static final int CHUNK = 256 * 1024;         // of a file, per client and round
    static final int DEFAULT_PORT = 8080;

    enum State { READING, RESPONDING, DRAINING }

    /** One client. The state decides the interest set and what the deadline means. */
    private final class Connection {
        final SocketChannel channel;
        final SelectionKey key;
        final ByteBuffer in = ByteBuffer.allocate(HttpRequest.MAX_SIZE);
        State state = State.READING;
        boolean started;                         // a request has begun
        boolean ended;                           // the input is over
        boolean last;                            // the last response of this connection
        long deadline;
        HttpResponse response;
        ByteBuffer start;
        long sent;                               // bytes of the file

        Connection(SocketChannel channel) throws IOException {
            this.channel = channel;
            try {
                channel.configureBlocking(false);
                channel.setOption(StandardSocketOptions.TCP_NODELAY, true);
                key = channel.register(selector, SelectionKey.OP_READ);
            } catch (IOException e) {
                channel.close();                 // the client has already gone
                throw e;
            }
            key.attach(this);
            expireIn(SocketHttpServer.IDLE_MS);
        }

        void expireIn(long millis) {
            deadline = System.nanoTime() + millis * 1_000_000;
        }

        void ready() throws IOException {
            if (state == State.DRAINING) {
                if (channel.read(in.clear()) < 0) {
                    close(this);
                }
                return;
            }
            if (state == State.READING) {
                ended = channel.read(in) < 0;
            }
            advance();
        }

        /** Goes on until the input or the send buffer stops it. */
        void advance() throws IOException {
            while (state == State.RESPONDING || nextRequest()) {
                if (!send()) {
                    key.interestOps(SelectionKey.OP_WRITE);
                    return;
                }
                response.close();
                key.interestOps(SelectionKey.OP_READ);
                if (last) {
                    channel.shutdownOutput();    // as in the blocking server
                    state = State.DRAINING;
                    expireIn(SocketHttpServer.DRAIN_MS);
                    return;
                }
                state = State.READING;
                started = false;
                expireIn(SocketHttpServer.IDLE_MS);
            }
            if (ended) {
                close(this);
            }
        }

        boolean nextRequest() {
            try {
                HttpRequest request = HttpRequest.parse(in.flip());
                in.compact();
                if (request == null) {
                    if (!started && in.position() > 0) {
                        started = true;
                        expireIn(SocketHttpServer.REQUEST_MS);
                    }
                    return false;
                }
                respond(site.answer(request), !request.keepAlive());
            } catch (HttpRequest.Rejected e) {
                respond(HttpResponse.error(e.status, null), true);
            }
            return true;
        }

        void respond(HttpResponse r, boolean isLast) {
            response = r;
            last = isLast;
            start = r.start(isLast);
            sent = 0;
            state = State.RESPONDING;
            deadline = System.nanoTime() + r.budgetNanos();
        }

        /** One step; returns true when the whole response is with the kernel. */
        boolean send() throws IOException {
            if (start.hasRemaining()) {
                channel.write(start);
            }
            if (start.hasRemaining() || response.file == null) {
                return !start.hasRemaining();
            }
            long n = response.file.transferTo(sent,
                    Math.min(CHUNK, response.length - sent), channel);
            if (n == 0 && response.file.size() < response.length) {
                throw new IOException("the file became shorter");
            }
            sent += n;
            return sent == response.length;
        }

        void expired() throws IOException {
            if (state == State.READING && started) {
                respond(HttpResponse.error(408, null), true);
                advance();
            } else {
                close(this);
            }
        }
    }

    final ServerSocketChannel listener = ServerSocketChannel.open();
    private final Selector selector = Selector.open();
    private final FileSite site;
    private final Set<Connection> open = ConcurrentHashMap.newKeySet();
    private volatile int connections;

    NioHttpServer(FileSite site, int port) throws IOException {
        this.site = site;
        listener.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), port),
                128);
        listener.configureBlocking(false);
        listener.register(selector, SelectionKey.OP_ACCEPT);
    }

    SocketAddress address() throws IOException {
        return listener.getLocalAddress();
    }

    /** The connections that are being served now. */
    int connections() {
        return connections;
    }

    @Override
    public void run() {
        long nextSweep = System.nanoTime();
        try {
            while (selector.isOpen()) {
                selector.select(key -> handle(key, false), 100);
                long now = System.nanoTime();
                if (now - nextSweep >= 0) {
                    sweep(now);
                    nextSweep = now + 100_000_000;
                }
            }
        } catch (ClosedSelectorException e) {
            // close() was called from another thread: the loop ends
        } catch (IOException e) {
            throw new IllegalStateException("the selector failed", e);
        }
    }

    /** Stops the loop, closes the listener, and every connection with its open file. */
    @Override
    public void close() throws IOException {
        selector.close();
        listener.close();
        for (Connection c : new ArrayList<>(open)) {
            close(c);
        }
    }

    private void sweep(long now) {
        for (SelectionKey key : selector.keys()) {
            if (!key.isValid()) {
                continue;
            }
            if (!(key.attachment() instanceof Connection c)) {
                key.interestOps(SelectionKey.OP_ACCEPT);
            } else if (now - c.deadline > 0) {
                handle(key, true);
            }
        }
    }

    /** An exception ends one connection, never the loop. */
    private void handle(SelectionKey key, boolean expired) {
        Connection c = (Connection) key.attachment();
        try {
            if (c == null) {
                accept(key);
            } else if (expired) {
                c.expired();
            } else {
                c.ready();
            }
        } catch (IOException | RuntimeException e) {
            if (c != null) {
                close(c);
            }
        }
    }

    private void accept(SelectionKey door) throws IOException {
        SocketChannel ch;
        while ((ch = next(door)) != null) {
            if (connections >= SocketHttpServer.MAX_CONNECTIONS) {
                ch.close();
            } else {
                open.add(new Connection(ch));
                connections++;
            }
        }
    }

    /** The next client, or null. Without a free descriptor, the door closes. */
    private SocketChannel next(SelectionKey door) {
        try {
            return listener.accept();
        } catch (IOException e) {
            door.interestOps(0);                 // the next sweep opens it again
            return null;
        }
    }

    private void close(Connection c) {
        if (!open.remove(c)) {
            return;                              // already closed: count it once
        }
        connections--;
        try {
            c.channel.close();
            if (c.response != null) {
                c.response.close();              // an open file, perhaps
            }
        } catch (IOException e) {
            // the connection is gone either way
        }
    }

    /** Usage: [folder [port]]. Without arguments it serves a demo page on port 8080. */
    static void main(String[] args) throws IOException {
        Path folder = args.length > 0 ? Path.of(args[0]) : FileSite.demoFolder();
        int port = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_PORT;
        NioHttpServer server = new NioHttpServer(new FileSite(folder), port);
        IO.println("http:/" + server.address() + " serving " + folder);
        server.run();
    }
}
