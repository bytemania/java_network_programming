package com.net.ch9;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;

/** A shop in which almost everything hangs. Made to be dumped. */
public class HungShop {

    static class Stock { }
    static class Account { }
    static class Journal { }

    static final Stock STOCK = new Stock();
    static final Account ACCOUNT = new Account();
    static final Journal JOURNAL = new Journal();
    static final CountDownLatch BOTH = new CountDownLatch(2);
    static volatile long sum;

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket prices = new ServerSocket(0, 5, loopback);  // never answers
             Socket a = new Socket(loopback, prices.getLocalPort());
             Socket b = new Socket(loopback, prices.getLocalPort())) {
            start("order-1", () -> sell(a));
            Thread.sleep(200);                       // order-1 has the stock now
            start("order-2", () -> sell(a));
            start("order-3", () -> sell(a));
            start("refund", () -> book(ACCOUNT, JOURNAL));
            start("invoice", () -> book(JOURNAL, ACCOUNT));
            start("report", HungShop::count);
            start("mailer", () -> new LinkedBlockingQueue<String>().take());
            Thread.ofVirtual().name("order-4").start(() -> askPrice(b));
            IO.println("process " + ProcessHandle.current().pid());
            Thread.sleep(600_000);
        }
    }

    interface Work { void run() throws Exception; }

    static void start(String name, Work work) {
        Thread.ofPlatform().daemon().name(name).start(() -> {
            try {
                work.run();
            } catch (Exception e) {
                IO.println(name + ": " + e);
            }
        });
    }

    static void sell(Socket s) {
        synchronized (STOCK) {
            askPrice(s);                             // slow, and it keeps the lock
        }
    }

    static int askPrice(Socket s) {
        try {
            return s.getInputStream().read();
        } catch (IOException e) {
            return -1;
        }
    }

    static void book(Object first, Object second) throws InterruptedException {
        synchronized (first) {
            BOTH.countDown();
            BOTH.await();                            // both have their first lock
            synchronized (second) {
                sum++;
            }
        }
    }

    static void count() {
        while (true) {
            sum++;
        }
    }
}
