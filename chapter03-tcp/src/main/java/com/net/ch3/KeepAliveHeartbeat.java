package com.net.ch3;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.StandardSocketOptions;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import jdk.net.ExtendedSocketOptions;

/** TCP keep-alive settings, and a heartbeat that finds a peer that hangs. */
public class KeepAliveHeartbeat {

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback);
                Socket s = new Socket()) {
            Thread.ofVirtual().start(() -> hangAfterThree(listener, 60_000));
            int port = listener.getLocalPort();
            s.connect(new InetSocketAddress(loopback, port), 2_000);

            // Keep-alive: probe after 60 s of silence, every 5 s, give up after 4
            IO.println(keepAlive(s, 60, 5, 4));

            // Heartbeat: one PING every 500 ms, a PONG must come within 1 s
            heartbeat(s, 500, 1_000, IO::println);
        }
    }

    /** Turns keep-alive on, sets the three timers, and reads them back. */
    static String keepAlive(Socket s, int idleSeconds, int intervalSeconds, int probes)
            throws IOException {
        s.setOption(StandardSocketOptions.SO_KEEPALIVE, true);
        s.setOption(ExtendedSocketOptions.TCP_KEEPIDLE, idleSeconds);
        s.setOption(ExtendedSocketOptions.TCP_KEEPINTERVAL, intervalSeconds);
        s.setOption(ExtendedSocketOptions.TCP_KEEPCOUNT, probes);
        int idle = s.getOption(ExtendedSocketOptions.TCP_KEEPIDLE);
        int interval = s.getOption(ExtendedSocketOptions.TCP_KEEPINTERVAL);
        int count = s.getOption(ExtendedSocketOptions.TCP_KEEPCOUNT);
        return "keep-alive on: idle %d s, interval %d s, count %d; a dead peer is"
                .formatted(idle, interval, count)
                + " found after %d s".formatted(idle + interval * count);
    }

    /**
     * Sends PING n every interval until a PONG fails to come within the timeout.
     *
     * @return the number of PONGs received before the peer was declared dead
     */
    static int heartbeat(Socket s, long intervalMillis, int timeoutMillis,
            Consumer<String> log) throws IOException, InterruptedException {
        s.setSoTimeout(timeoutMillis);
        PrintWriter out = new PrintWriter(s.getOutputStream(), true,
                StandardCharsets.US_ASCII);
        BufferedReader in = new BufferedReader(new InputStreamReader(
                s.getInputStream(), StandardCharsets.US_ASCII));
        long start = System.nanoTime();
        int answered = 0;
        for (int i = 1; ; i++) {
            out.println("PING " + i);
            try {
                String answer = in.readLine();
                log.accept("%5.1f s  sent PING %d, got %s"
                        .formatted((System.nanoTime() - start) / 1e9, i, answer));
                answered++;
            } catch (SocketTimeoutException e) {
                log.accept(("%5.1f s  sent PING %d, no PONG within %d ms:"
                        + " peer declared dead, connection closed")
                        .formatted((System.nanoTime() - start) / 1e9, i, timeoutMillis));
                return answered;
            }
            Thread.sleep(intervalMillis);
        }
    }

    /** Answers three pings, then stops reading and writing without closing. */
    static void hangAfterThree(ServerSocket listener, long hangMillis) {
        try (Socket c = listener.accept()) {
            BufferedReader in = new BufferedReader(new InputStreamReader(
                    c.getInputStream(), StandardCharsets.US_ASCII));
            PrintWriter out = new PrintWriter(c.getOutputStream(), true,
                    StandardCharsets.US_ASCII);
            for (int i = 0; i < 3; i++) {
                out.println(in.readLine().replace("PING", "PONG"));
            }
            Thread.sleep(hangMillis);       // hung: the kernel still answers for it
        } catch (IOException | InterruptedException e) {
            // the program ended
        }
    }
}
