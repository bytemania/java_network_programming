package com.net.appb;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/** An HTTP/1.1 server with blocking sockets and one virtual thread per connection. */
public class SocketHttpServer implements Runnable, AutoCloseable {

    static final int MAX_CONNECTIONS = 1_000;
    static final int REQUEST_MS = 2_000;         // from the first byte to the last
    static final int IDLE_MS = 5_000;            // between two requests
    static final int DRAIN_MS = 1_000;           // after the last response
    static final int DEFAULT_PORT = 8081;

    final ServerSocket listener;
    private final FileSite site;
    private final Semaphore free = new Semaphore(MAX_CONNECTIONS);
    private final Set<Socket> open = ConcurrentHashMap.newKeySet();
    private final ScheduledThreadPoolExecutor timer = new ScheduledThreadPoolExecutor(
            1, Thread.ofPlatform().daemon().factory());

    SocketHttpServer(FileSite site, int port) throws IOException {
        this.site = site;
        listener = new ServerSocket(port, 128, InetAddress.getLoopbackAddress());
        timer.setRemoveOnCancelPolicy(true);
    }

    SocketAddress address() {
        return listener.getLocalSocketAddress();
    }

    /** The connections that are being served now. */
    int connections() {
        return MAX_CONNECTIONS - free.availablePermits();
    }

    @Override
    public void run() {
        while (!listener.isClosed()) {
            try {
                Socket s = listener.accept();
                if (free.tryAcquire()) {
                    open.add(s);
                    Thread.ofVirtual().start(() -> handle(s));
                } else {
                    s.close();
                }
            } catch (IOException e) {            // no descriptor is free
                LockSupport.parkNanos(100_000_000);
            }
        }
    }

    /** Stops accepting, closes every open connection, and stops the alarms. */
    @Override
    public void close() throws IOException {
        listener.close();
        for (Socket s : open) {
            try {
                s.close();
            } catch (IOException e) {
                // the connection is gone either way
            }
        }
        timer.shutdownNow();
    }

    private void handle(Socket s) {
        try (s) {
            s.setTcpNoDelay(true);
            serve(s);
        } catch (IOException e) {
            // the client is gone or too slow; only this connection ends
        } finally {
            open.remove(s);
            free.release();
        }
    }

    private void serve(Socket s) throws IOException {
        ByteBuffer in = ByteBuffer.allocate(HttpRequest.MAX_SIZE);
        boolean last = false;
        while (!last) {
            HttpResponse response;
            try {
                HttpRequest request = next(s, in);
                if (request == null) {
                    return;                      // end of stream, or idle too long
                }
                response = site.answer(request);
                last = !request.keepAlive();
            } catch (HttpRequest.Rejected e) {
                response = HttpResponse.error(e.status, null);
                last = true;                     // the framing cannot be trusted
            }
            try (HttpResponse r = response) {
                send(s, r, last);
            }
        }
        drain(s);
    }

    /** Reads until the buffer holds a complete request. */
    private HttpRequest next(Socket s, ByteBuffer in)
            throws IOException, HttpRequest.Rejected {
        long deadline = System.nanoTime() + IDLE_MS * 1_000_000L;
        boolean begun = false;                   // no byte of a request yet
        while (true) {
            HttpRequest request = HttpRequest.parse(in.flip());
            in.compact();
            if (request != null) {
                return request;
            }
            if (!begun && in.position() > 0) {
                begun = true;
                deadline = System.nanoTime() + REQUEST_MS * 1_000_000L;
            }
            long left = (deadline - System.nanoTime()) / 1_000_000;
            if (left <= 0) {
                HttpRequest.require(!begun, 408);
                return null;                     // idle too long
            }
            try {
                s.setSoTimeout((int) left);
                int n = s.getInputStream().read(in.array(), in.position(),
                        in.remaining());
                if (n < 0) {
                    return null;
                }
                in.position(in.position() + n);
            } catch (SocketTimeoutException e) {
                // now the time is over, and the loop sees it
            }
        }
    }

    private void send(Socket s, HttpResponse r, boolean last) throws IOException {
        ScheduledFuture<?> alarm = timer.schedule(() -> {
            s.close();                           // a write has no timeout of its own
            return null;
        }, r.budgetNanos(), TimeUnit.NANOSECONDS);
        try {
            OutputStream out = s.getOutputStream();
            ByteBuffer start = r.start(last);
            out.write(start.array(), 0, start.limit());
            if (r.file == null) {
                return;
            }
            ByteBuffer chunk = ByteBuffer.allocate(64 * 1024);
            for (long left = r.length; left > 0; left -= chunk.position()) {
                chunk.clear().limit((int) Math.min(left, chunk.capacity()));
                if (r.file.read(chunk) < 0) {
                    throw new IOException("the file became shorter");
                }
                out.write(chunk.array(), 0, chunk.position());
            }
        } finally {
            alarm.cancel(false);
        }
    }

    /** RFC 9112, 9.6: a close with unread input could destroy the last response. */
    private static void drain(Socket s) throws IOException {
        s.shutdownOutput();
        byte[] rest = new byte[8 * 1024];
        long end = System.nanoTime() + DRAIN_MS * 1_000_000L;
        long left;
        while ((left = (end - System.nanoTime()) / 1_000_000) > 0) {
            s.setSoTimeout((int) left);
            if (s.getInputStream().read(rest) < 0) {
                return;
            }
        }
    }

    /** Usage: [folder [port]]. Without arguments it serves a demo page on port 8081. */
    static void main(String[] args) throws IOException {
        Path folder = args.length > 0 ? Path.of(args[0]) : FileSite.demoFolder();
        int port = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_PORT;
        SocketHttpServer server = new SocketHttpServer(new FileSite(folder), port);
        IO.println("http:/" + server.address() + " serving " + folder);
        server.run();
    }
}
