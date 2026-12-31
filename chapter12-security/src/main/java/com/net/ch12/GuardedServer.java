package com.net.ch12;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/** Has a limited number of places, and an alarm clock for each connection. */
final class GuardedServer implements AutoCloseable {

    static final int REQUEST = 10;

    final ServerSocket listener =
            new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    private final ScheduledExecutorService clock =
            Executors.newSingleThreadScheduledExecutor();
    private final Semaphore places;
    private final int alarmMillis;

    GuardedServer(int places, int alarmMillis) throws IOException {
        this.places = new Semaphore(places);
        this.alarmMillis = alarmMillis;
        Thread.ofVirtual().start(this::accept);
    }

    private void accept() {
        while (!listener.isClosed()) {
            try {
                Socket s = listener.accept();
                if (places.tryAcquire()) {
                    Thread.ofVirtual().start(() -> serve(s));
                } else {
                    s.close();                           // full: say so at once
                }
            } catch (IOException e) {                    // no descriptor is free
                LockSupport.parkNanos(100_000_000);      // wait 0.1 s, then go on
            }
        }
    }

    /** One request of ten bytes, before the alarm closes the socket. */
    private void serve(Socket s) {
        ScheduledFuture<?> alarm = clock.schedule(() -> close(s), alarmMillis,
                TimeUnit.MILLISECONDS);
        try (s) {
            s.setSoTimeout(1_000);                       // for one read
            if (s.getInputStream().readNBytes(REQUEST).length == REQUEST) {
                alarm.cancel(false);                     // the request is complete
                s.getOutputStream().write('!');
            }
        } catch (IOException e) {
            // too slow, or gone
        } finally {
            alarm.cancel(false);
            places.release();
        }
    }

    /** Closes without a complaint; also used by the alarm. */
    static void close(Socket s) {
        try {
            s.close();                                   // wakes up the reader
        } catch (IOException e) {
            // it is gone either way
        }
    }

    @Override
    public void close() throws IOException {
        listener.close();
        clock.shutdownNow();
    }
}
