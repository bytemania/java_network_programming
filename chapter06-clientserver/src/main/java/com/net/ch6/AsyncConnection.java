package com.net.ch6;

import java.io.EOFException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.channels.SocketChannel;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** A client connection for many calls at once. Each call returns a future. */
final class AsyncConnection implements FrameConnection.Listener {

    final EventLoop loop;
    final long created = System.nanoTime();
    private final Ed25519PrivateKeyParameters key;
    private final long timeoutMillis;
    private final Map<Integer, CompletableFuture<Frame>> waiting = new HashMap<>();
    private final CompletableFuture<AsyncConnection> login =
            new CompletableFuture<>();
    private FrameConnection frames;
    private int lastId;
    private boolean silent;                      // nothing came since a timeout

    private AsyncConnection(EventLoop loop, Ed25519PrivateKeyParameters key,
            long timeoutMillis) {
        this.loop = loop;
        this.key = key;
        this.timeoutMillis = timeoutMillis;
    }

    /** Completes when the connection is open and logged in. */
    static CompletableFuture<AsyncConnection> open(EventLoop loop,
            InetSocketAddress server, Ed25519PrivateKeyParameters key,
            long timeoutMillis) {
        AsyncConnection c = new AsyncConnection(loop, key, timeoutMillis);
        loop.execute(() -> {
            try {
                SocketChannel channel = SocketChannel.open();
                c.frames = new FrameConnection(loop, channel, c);
                channel.connect(server);
                c.frames.update();
                loop.after(timeoutMillis, () -> {
                    if (!c.login.isDone()) {
                        c.frames.close(new TimeoutException("no login in time"));
                    }
                });
            } catch (IOException e) {
                c.login.completeExceptionally(e);
            }
        });
        return c.login;
    }

    /** Sends a request; may be called from any thread. */
    CompletableFuture<Frame> call(byte type, byte[] payload) {
        CompletableFuture<Frame> answer = new CompletableFuture<>();
        loop.execute(() -> {
            if (frames.closed) {
                answer.completeExceptionally(new EOFException("connection closed"));
                return;
            }
            int id = ++lastId;
            waiting.put(id, answer);
            frames.send(new Frame(id, type, payload));
            loop.after(timeoutMillis, () -> {
                if (waiting.remove(id) != null) {
                    silent = true;
                    answer.completeExceptionally(new TimeoutException("no answer"));
                }
            });
        });
        return answer;
    }

    @Override
    public void frame(FrameConnection c, Frame f) throws IOException {
        silent = false;
        if (login.isDone()) {
            CompletableFuture<Frame> answer = waiting.remove(f.id());
            if (answer != null) {                // null: it came after the timeout
                answer.complete(f);
            }
        } else if (f.type() == Frame.CHALLENGE) {
            c.send(new Frame(0, Frame.LOGIN, Login.answer(key, f.payload())));
        } else if (f.type() == Frame.OK) {
            login.complete(this);
        } else {
            throw new IOException("login refused");
        }
    }

    @Override
    public void closed(FrameConnection c, Exception why) {
        Exception e = why != null ? why : new EOFException("closed by the server");
        login.completeExceptionally(e);
        waiting.values().forEach(f -> f.completeExceptionally(e));
        waiting.clear();
    }

    /** Only for the loop. */
    boolean usable() {
        return !frames.closed && !silent;
    }

    void close() {
        loop.execute(() -> frames.close(null));
    }
}
