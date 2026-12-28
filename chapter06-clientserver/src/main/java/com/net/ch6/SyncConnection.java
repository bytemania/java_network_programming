package com.net.ch6;

import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ProtocolException;
import java.net.Socket;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;

/** A blocking client connection that is logged in and serves one call at a time. */
final class SyncConnection implements Closeable {

    final long created = System.nanoTime();
    private final Socket socket = new Socket();
    private boolean broken;                      // the state of the stream is unknown
    private int lastId;

    SyncConnection(InetSocketAddress server, Ed25519PrivateKeyParameters key,
            int timeoutMillis) throws IOException {
        try {
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(timeoutMillis);
            socket.connect(server, timeoutMillis);
            Frame first = Frame.read(socket.getInputStream());
            if (first == null || first.type() != Frame.CHALLENGE) {
                throw new IOException(first == null ? "closed" : "server is busy");
            }
            Frame reply = exchange(new Frame(0, Frame.LOGIN,
                    Login.answer(key, first.payload())));
            if (reply.type() != Frame.OK) {
                throw new IOException("login refused");
            }
        } catch (IOException e) {
            socket.close();
            throw e;
        }
    }

    Frame call(byte type, byte[] payload) throws IOException {
        return exchange(new Frame(++lastId, type, payload));
    }

    private Frame exchange(Frame request) throws IOException {
        if (broken) {
            throw new IOException("this connection is broken");
        }
        broken = true;                           // until the answer is complete
        socket.getOutputStream().write(request.encode().array());
        Frame answer = Frame.read(socket.getInputStream());
        if (answer == null) {
            throw new EOFException("closed by the server");
        }
        if (answer.id() != request.id()) {
            throw new ProtocolException("answer to request " + answer.id()
                    + " instead of " + request.id());
        }
        broken = false;
        return answer;
    }

    boolean usable() {
        return !broken && !socket.isClosed();
    }

    /** One round trip shows whether the server is still there. */
    boolean ping(int timeoutMillis) {
        try {
            int before = socket.getSoTimeout();
            socket.setSoTimeout(timeoutMillis);
            boolean alive = call(Frame.PING, new byte[0]).type() == Frame.OK;
            socket.setSoTimeout(before);
            return alive;
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
