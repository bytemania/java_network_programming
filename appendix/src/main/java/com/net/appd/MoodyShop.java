package com.net.appd;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicInteger;

/** A shop that hangs from time to time, and then works again. */
public class MoodyShop {

    static class Stock { }

    static final Stock STOCK = new Stock();
    static final AtomicInteger DONE = new AtomicInteger();

    static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : ownPrices();
        try (Socket prices = new Socket(InetAddress.getLoopbackAddress(), port)) {
            for (int i = 1; i <= 4; i++) {
                Thread.ofPlatform().daemon().name("order-" + i)
                        .start(() -> work(prices));
            }
            for (int second = 1; second <= 12; second++) {
                Thread.sleep(1_000);
                IO.println("second %2d: %3d orders".formatted(second,
                        DONE.getAndSet(0)));
            }
        }
    }

    static void work(Socket prices) {
        try {
            while (true) {
                sell(prices);
                DONE.incrementAndGet();
                Thread.sleep(25);
            }
        } catch (IOException | InterruptedException e) {
            // the shop closes
        }
    }

    static void sell(Socket prices) throws IOException {
        synchronized (STOCK) {
            prices.getOutputStream().write(1);
            prices.getInputStream().read();          // all others wait for us
        }
    }

    /** Without arguments, the shop brings a price server of its own. */
    static int ownPrices() throws IOException {
        var listener = new java.net.ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        Thread.ofPlatform().daemon().name("prices").start(() -> {
            try (listener; Socket s = listener.accept()) {
                SlowPrices.answer(s);
            } catch (IOException | InterruptedException e) {
                // the shop has gone
            }
        });
        return listener.getLocalPort();
    }
}
