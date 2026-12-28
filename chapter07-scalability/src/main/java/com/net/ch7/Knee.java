package com.net.ch7;

import java.util.concurrent.Semaphore;

/** What happens to the answer times when a server comes close to its limit. */
final class Knee {

    /** Arguments: the highest rate in messages per second, and the seconds for each step. */
    static void main(String[] args) throws Exception {
        int highest = args.length > 0 ? Integer.parseInt(args[0]) : 1000;
        int seconds = args.length > 1 ? Integer.parseInt(args[1]) : 4;
        int port = new BlockingEcho(Thread.ofVirtual().factory(), database(8))
                .listener.getLocalPort();
        new Load(port, 500, 300, 1);             // warm up
        IO.println("messages/s    median      99 %");
        for (int rate = 100; rate <= highest; rate += 100) {
            Load load = new Load(port, 500, rate, seconds);
            IO.println("%10d %6.1f ms %6.1f ms".formatted(rate, load.percentile(50),
                    load.percentile(99)));
        }
    }

    /** The work of a pretended database: it serves only so many calls at a time, 8 ms each. */
    static Runnable database(int size) {
        Semaphore places = new Semaphore(size);
        return () -> {
            places.acquireUninterruptibly();
            OpenOrClosed.sleep(8);
            places.release();
        };
    }
}
