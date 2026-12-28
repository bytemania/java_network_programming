package com.net.ch7;

import java.util.concurrent.atomic.AtomicInteger;

/** The answer times of four designs, without and with some slow messages. */
final class CompareDesigns {

    /** Arguments: the messages per second, and the seconds of each measurement. */
    static void main(String[] args) throws Exception {
        int rate = args.length > 0 ? Integer.parseInt(args[0]) : 10_000;
        int seconds = args.length > 1 ? Integer.parseInt(args[1]) : 4;
        for (boolean slow : new boolean[] {false, true}) {
            IO.println(slow ? "one message in 1000 waits for 20 ms"
                    : "no slow messages");
            measure("one loop", new LoopEcho(1, work(slow))
                    .listener.socket().getLocalPort(), rate, seconds);
            measure("four loops", new LoopEcho(4, work(slow))
                    .listener.socket().getLocalPort(), rate, seconds);
            measure("platform threads", new BlockingEcho(
                    Thread.ofPlatform().daemon().factory(), work(slow))
                    .listener.getLocalPort(), rate, seconds);
            measure("virtual threads", new BlockingEcho(
                    Thread.ofVirtual().factory(), work(slow))
                    .listener.getLocalPort(), rate, seconds);
        }
    }

    static Runnable work(boolean slow) {
        AtomicInteger count = new AtomicInteger();
        return () -> {
            if (slow && count.incrementAndGet() % 1_000 == 0) {
                OpenOrClosed.sleep(20);          // for example, a query
            }
        };
    }

    /** 500 connections send rate messages per second in total. */
    static void measure(String name, int port, int rate, int seconds)
            throws Exception {
        new Load(port, 500, rate, 1);            // warm up
        Load load = new Load(port, 500, rate, seconds);
        IO.println(("  %-17s median %5.2f ms   90 %% %5.2f ms"
                + "   99 %% %5.2f ms").formatted(name, load.percentile(50),
                load.percentile(90), load.percentile(99)));
    }
}
