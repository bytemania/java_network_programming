package com.net.ch7;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

/** Opens up to 10,000 connections and asks the server what they cost. */
final class ManyConnections {

    /** Argument: the number of connections to open to each design. */
    static void main(String[] args) throws Exception {
        int wanted = args.length > 0 ? Integer.parseInt(args[0]) : 10_000;
        IO.println("design    connections  threads  memory  per connection");
        for (String design : List.of("platform", "virtual", "1")) {
            Process server = Server.start(design, 0);
            BufferedReader in = server.inputReader();
            PrintWriter out = new PrintWriter(server.outputWriter(), true);
            int port = Integer.parseInt(in.readLine());

            List<Socket> open = new ArrayList<>();
            long before = report(in, out)[0];
            while (open.size() < wanted && connect(port, open)) {
                // one more
            }
            long[] after = report(in, out);
            IO.println("%-10s %10d %8d %3d MiB %11.1f KiB".formatted(
                    design.equals("1") ? "one loop" : design, open.size(), after[1],
                    after[0] / 1024, (after[0] - before) / (double) open.size()));
            for (Socket s : open) {
                s.close();
            }
            server.destroy();
        }
    }

    /** Opens a connection and sends one message, to be sure that it is served. */
    static boolean connect(int port, List<Socket> open) {
        try {
            Socket s = new Socket(InetAddress.getLoopbackAddress(), port);
            s.setSoLinger(true, 0);              // leaves no TIME_WAIT behind
            s.getOutputStream().write(new byte[8]);
            new DataInputStream(s.getInputStream()).readLong();
            return open.add(s);
        } catch (IOException e) {
            IO.println("connection " + (open.size() + 1) + ": " + e);
            return false;
        }
    }

    /** Memory in KiB, and the number of threads. */
    static long[] report(BufferedReader in, PrintWriter out) throws IOException {
        out.println();
        String[] numbers = in.readLine().split(" ");
        return new long[] {Long.parseLong(numbers[0]), Long.parseLong(numbers[1])};
    }
}
