package com.net.ch11;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** Shop, kitchen and store work 300 ms each. The customer waits only 500 ms. */
public class Chain {

    static final int WORK = 300, PATIENCE = 500, NO_LIMIT = Integer.MAX_VALUE;
    static long start;

    static void main() throws Exception {
        int store = service("store", 0);
        int kitchen = service("kitchen", store);
        int shop = service("shop", kitchen);
        order("no deadline in the request", shop, NO_LIMIT);
        order("with a deadline", shop, PATIENCE);
    }

    static void order(String title, int port, int left) throws Exception {
        IO.println(title);
        start = System.nanoTime();
        log("customer", call(port, left, PATIENCE) ? "has the tea" : "gives up");
        Thread.sleep(1_000);                         // watch who is still working
    }

    /** The request is one number: how many milliseconds are left. */
    static boolean call(int port, int left, int timeout) {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            s.setSoTimeout(timeout);
            new DataOutputStream(s.getOutputStream()).writeInt(left);
            return s.getInputStream().read() == 1;
        } catch (IOException e) {
            return false;
        }
    }

    /** Starts a service on a free port; next is the service that it asks, or 0. */
    static int service(String name, int next) throws IOException {
        ServerSocket listener =
                new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.ofVirtual().start(() -> {
            while (true) {
                try (Socket s = listener.accept()) {
                    int left = new DataInputStream(s.getInputStream()).readInt();
                    s.getOutputStream().write(work(name, left, next) ? 1 : 0);
                } catch (IOException | InterruptedException e) {
                    log(name, "nobody wants my answer");
                }
            }
        });
        return listener.getLocalPort();
    }

    /** Refuses if the time left is too short; otherwise works and asks the next one. */
    static boolean work(String name, int left, int next) throws InterruptedException {
        if (left < WORK) {
            log(name, "refuses, only " + left + " ms left");
            return false;
        }
        long begin = System.nanoTime();
        Thread.sleep(WORK);
        log(name, "has worked " + WORK + " ms");
        int used = (int) ((System.nanoTime() - begin) / 1_000_000);
        int rest = left == NO_LIMIT ? NO_LIMIT : left - used;
        return next == 0 || call(next, rest, 5_000);
    }

    static void log(String who, String what) {
        IO.println("  %4d ms  %-8s %s".formatted(
                (System.nanoTime() - start) / 1_000_000, who, what));
    }
}
