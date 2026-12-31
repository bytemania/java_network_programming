package com.net.ch6;

import java.io.IOException;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.SocketChannel;
import java.util.ArrayDeque;
import java.util.Deque;

/** Sends and receives frames without blocking. Only its loop may touch it. */
final class FrameConnection implements EventLoop.Handler {

    interface Listener {
        void frame(FrameConnection c, Frame f) throws IOException;

        void closed(FrameConnection c, Exception why);
    }

    static final int HIGH_WATER = 256 * 1024;    // queued output that stops reading
    static final int MAX_BUSY = 64;              // requests without an answer
    static final long FRAME_NANOS = 1_000_000_000L;   // for the rest of a frame

    final EventLoop loop;
    private final SocketChannel channel;
    private final SelectionKey key;
    private final Listener listener;
    private final Deque<ByteBuffer> out = new ArrayDeque<>();
    private ByteBuffer in;                       // null while nothing is half read
    private long halfSince;                      // 0 when no frame is half read
    private int queued;
    private boolean decoding;
    private boolean ending;                      // close as soon as nothing is open
    boolean closed;
    int busy;                                    // counted by a server

    FrameConnection(EventLoop loop, SocketChannel channel, Listener listener)
            throws IOException {
        this.loop = loop;
        this.channel = channel;
        this.listener = listener;
        try {
            channel.configureBlocking(false);
            channel.setOption(StandardSocketOptions.TCP_NODELAY, true);
            key = channel.register(loop.selector, channel.isConnected()
                    ? SelectionKey.OP_READ : SelectionKey.OP_CONNECT, this);
        } catch (IOException e) {
            channel.close();                     // the peer has already gone
            throw e;
        }
    }

    @Override
    public void ready(SelectionKey k) throws IOException {
        if (k.isConnectable()) {
            channel.finishConnect();
        }
        if (k.isReadable()) {
            read();
        }
        update();
    }

    private void read() throws IOException {
        if (in == null && (in = loop.buffers.take()) == null) {
            throw new IOException("no buffer free");
        }
        if (channel.read(in) < 0) {
            finish();                            // answers may still be under way
        } else {
            decode();
        }
    }

    private void decode() throws IOException {
        decoding = true;                         // a listener may call send
        in.flip();
        Frame f;
        while (!closed && mayRead() && (f = Frame.decode(in)) != null) {
            halfSince = 0;                       // this frame is complete
            listener.frame(this, f);
        }
        decoding = false;
        if (!closed && in.compact().position() == 0) {
            loop.buffers.give(in);               // an idle connection holds none
            in = null;
        }
        if (in == null || !mayRead()) {
            halfSince = 0;
        } else if (halfSince == 0) {
            halfSince = System.nanoTime();       // the first half has just come
        }
    }

    /** Has the rest of a frame been missing for too long? */
    boolean late() {
        return halfSince != 0 && System.nanoTime() - halfSince > FRAME_NANOS;
    }

    private boolean mayRead() {
        return !ending && busy < MAX_BUSY && queued < HIGH_WATER;
    }

    void send(Frame f) {
        if (!closed) {
            ByteBuffer b = f.encode();
            out.add(b);
            queued += b.remaining();
            update();
        }
    }

    /** Writes what fits, goes on reading if that is allowed again, sets interest. */
    void update() {
        try {
            while (!closed && !out.isEmpty() && channel.isConnected()) {
                queued -= channel.write(out.peek());
                if (out.peek().hasRemaining()) {
                    break;
                }
                out.remove();
            }
            if (!closed && in != null && !decoding && mayRead()) {
                decode();                        // frames kept back by a limit
            }
            if (!closed && ending && busy == 0 && out.isEmpty()) {
                close(null);
            }
            if (!closed && channel.isConnected()) {
                key.interestOps((mayRead() ? SelectionKey.OP_READ : 0)
                        | (out.isEmpty() ? 0 : SelectionKey.OP_WRITE));
            }
        } catch (IOException e) {
            close(e);
        }
    }

    /** Takes no new requests, and closes after the last answer. */
    void finish() {
        ending = true;
        update();
    }

    @Override
    public void failed(Exception e) {
        close(e);
    }

    void close(Exception why) {
        if (closed) {
            return;
        }
        closed = true;
        if (in != null) {
            loop.buffers.give(in);
            in = null;
        }
        try {
            channel.close();
        } catch (IOException e) {
            // closed either way
        }
        listener.closed(this, why);
    }
}
