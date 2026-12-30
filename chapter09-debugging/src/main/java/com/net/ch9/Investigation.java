package com.net.ch9;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Looks for the mistake in SickServer, one question after the other (macOS). */
public class Investigation {

    static void main() throws Exception {
        for (int timeout : new int[] {0, 1_000}) {
            IO.println("=== server with read timeout " + timeout);
            try (SickServer server = new SickServer(timeout)) {
                investigate(server.listener.getLocalPort());
            }
        }
    }

    /** The questions, in the order in which one would ask them. */
    static void investigate(int port) throws Exception {
        IO.println("healthy:   " + ask(port));
        List<Socket> silent = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            silent.add(new Socket(InetAddress.getLoopbackAddress(), port));
        }
        IO.println("later:     " + ask(port));

        Process netstat = new ProcessBuilder("netstat", "-an", "-p", "tcp").start();
        String all = new String(netstat.getInputStream().readAllBytes(),
                StandardCharsets.US_ASCII);
        IO.println("open:      " + all.lines().filter(l ->
                l.matches(".*\\." + port + " +127.*ESTABLISHED.*")).count());

        Thread.getAllStackTraces().forEach((thread, stack) -> {
            if (thread.getName().startsWith("worker")) {
                Arrays.stream(stack)             // the first line of our own code
                        .filter(f -> f.getClassName().endsWith("SickServer"))
                        .findFirst().ifPresent(f -> IO.println(
                                thread.getName() + ":  line " + f.getLineNumber()));
            }
        });
        for (Socket s : silent) {
            s.close();
        }
    }

    /** Sends one byte and waits at most two seconds for it to come back. */
    static String ask(int port) {
        long start = System.nanoTime();
        String result;
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            s.setSoTimeout(2_000);
            s.getOutputStream().write(7);
            result = "answer " + s.getInputStream().read();
        } catch (IOException e) {
            result = e.getMessage();
        }
        return result + " after " + (System.nanoTime() - start) / 1_000_000 + " ms";
    }
}
