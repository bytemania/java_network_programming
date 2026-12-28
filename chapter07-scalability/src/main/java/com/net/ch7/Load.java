package com.net.ch7;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.locks.LockSupport;

/** Sends messages at a chosen rate. Each message carries its planned start time. */
final class Load {

    private final long[] times;                  // in nanoseconds, one per answer
    private int answers;                         // guarded by this
    private boolean finished;                    // guarded by this

    /** Sends rate messages per second, spread over the connections. */
    Load(int port, int connections, int rate, int seconds) throws Exception {
        times = new long[rate * seconds];
        Arrays.fill(times, Long.MAX_VALUE);      // no answer: endlessly slow
        DataOutputStream[] out = new DataOutputStream[connections];
        for (int i = 0; i < connections; i++) {
            Socket s = new Socket(InetAddress.getLoopbackAddress(), port);
            s.setTcpNoDelay(true);
            s.setSoLinger(true, 0);              // leaves no TIME_WAIT behind
            out[i] = new DataOutputStream(s.getOutputStream());
            Thread.ofVirtual().start(() -> receive(s));
        }

        Random random = new Random(7);
        double planned = System.nanoTime();
        for (int i = 0; i < times.length; i++) {
            planned -= Math.log(1 - random.nextDouble()) * 1e9 / rate;
            while (System.nanoTime() < planned) {
                LockSupport.parkNanos((long) planned - System.nanoTime());
            }
            out[i % connections].writeLong((long) planned);
        }

        long end = System.nanoTime() + 10_000_000_000L;
        while (lost() > 0 && System.nanoTime() < end) {
            Thread.sleep(10);
        }
        for (DataOutputStream o : out) {
            o.close();
        }
        synchronized (this) {
            finished = true;                     // a late answer changes nothing
            Arrays.sort(times);
        }
    }

    private void receive(Socket s) {
        try (s) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            while (true) {
                long planned = in.readLong();
                record(System.nanoTime() - planned);
            }
        } catch (IOException e) {
            // closed after the last answer
        }
    }

    private synchronized void record(long time) {
        if (!finished) {
            times[answers++] = time;
        }
    }

    synchronized int lost() {
        return times.length - answers;
    }

    /** The time, in milliseconds, that p percent of the messages did not exceed. */
    synchronized double percentile(double p) {
        long time = times[(int) Math.ceil(times.length * p / 100) - 1];
        return time == Long.MAX_VALUE ? Double.POSITIVE_INFINITY : time / 1e6;
    }
}
