package com.net.appd;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import jdk.jfr.Configuration;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.Recording;

/** Records all the time, and saves the recording when a request hangs. */
public class Watchdog {

    @Name("shop.Stuck")
    @Label("Stuck Request")
    static class Stuck extends Event {
        String request;
        long millis;
        String place;
    }

    static final Map<Thread, Long> RUNNING = new ConcurrentHashMap<>();

    static void main(String[] args) throws Exception {
        try (Recording box = new Recording(Configuration.getConfiguration("default"));
             ServerSocket silent = new ServerSocket(0, 5,
                     InetAddress.getLoopbackAddress());
             Socket s = new Socket(silent.getInetAddress(), silent.getLocalPort())) {
            box.setMaxAge(Duration.ofMinutes(10));           // forget what is older
            box.start();
            Thread.ofVirtual().name("order-17").start(() -> handle(s));
            while (!reportStuck()) {
                Thread.sleep(500);
            }
            box.dump(Path.of(args.length > 0 ? args[0] : "stuck.jfr"));
            IO.println("saved " + (args.length > 0 ? args[0] : "stuck.jfr"));
        }
    }

    static void handle(Socket s) {
        RUNNING.put(Thread.currentThread(), System.nanoTime());
        try {
            s.getInputStream().read();                       // no answer, ever
        } catch (IOException e) {
            // the program ends
        } finally {
            RUNNING.remove(Thread.currentThread());
        }
    }

    /** Writes an event for each request that runs for more than two seconds. */
    static boolean reportStuck() {
        boolean found = false;
        for (Map.Entry<Thread, Long> entry : RUNNING.entrySet()) {
            Stuck event = new Stuck();
            event.millis = (System.nanoTime() - entry.getValue()) / 1_000_000;
            if (event.millis > 2_000) {
                event.request = entry.getKey().getName();
                event.place = ownCode(entry.getKey().getStackTrace());
                event.commit();
                found = true;
            }
        }
        return found;
    }

    static String ownCode(StackTraceElement[] stack) {
        for (StackTraceElement line : stack) {
            if (line.getClassName().startsWith("com.net")) {
                return line.toString();
            }
        }
        return "?";
    }
}
