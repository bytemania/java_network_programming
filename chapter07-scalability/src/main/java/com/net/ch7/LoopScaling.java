package com.net.ch7;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** How many messages per second a server answers with 1, 2, 4 and 8 event loops. */
final class LoopScaling {

    static final int CLIENTS = 64;

    /** Argument: the seconds of each measurement, after the warm-up. */
    static void main(String[] args) throws Exception {
        int seconds = args.length > 0 ? Integer.parseInt(args[0]) : 3;
        IO.println("design       no work   200 us of work");
        for (String design : List.of("1", "2", "4", "8", "virtual")) {
            IO.println("%-8s %8d/s %12d/s".formatted(design,
                    measure(design, 0, seconds), measure(design, 200, seconds)));
        }
    }

    static long measure(String design, int micros, int seconds) throws Exception {
        Process server = Server.start(design, micros);
        int port = Integer.parseInt(server.inputReader().readLine());
        AtomicLong answers = new AtomicLong();
        for (int i = 0; i < CLIENTS; i++) {
            Thread.ofVirtual().start(() -> askAgainAndAgain(port, answers));
        }
        Thread.sleep(1_500);                     // warm up
        long before = answers.get();
        Thread.sleep(seconds * 1_000L);
        long perSecond = (answers.get() - before) / seconds;
        server.destroy();                        // ends the clients as well
        server.waitFor();
        return perSecond;
    }

    static void askAgainAndAgain(int port, AtomicLong answers) {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            s.setTcpNoDelay(true);
            DataInputStream in = new DataInputStream(s.getInputStream());
            while (true) {
                s.getOutputStream().write(new byte[8]);
                in.readLong();
                answers.incrementAndGet();
            }
        } catch (IOException e) {
            // the server was stopped
        }
    }
}
