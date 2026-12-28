package com.net.ch8;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.security.SecureRandom;

/** What a puzzle costs the client, and what it costs the server. */
final class PuzzleDemo {

    static final int PUZZLES = 50;

    static void main() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        InetAddress address = InetAddress.ofLiteral("192.0.2.7");
        long minute = System.currentTimeMillis() / 60_000;
        run(new Puzzle(key, 12), 12, address, minute);          // warm up
        IO.println("bits   attempts   client      server");
        for (int bits = 8; bits <= 20; bits += 4) {
            IO.println(run(new Puzzle(key, bits), bits, address, minute));
        }
        Puzzle puzzle = new Puzzle(key, 20);
        InetSocketAddress mine = new InetSocketAddress(address, 50_000);
        long answer = Puzzle.solve(puzzle.question(mine, minute), 20);
        IO.println("my connection       "
                + puzzle.check(mine, minute, answer));
        IO.println("another connection  "
                + puzzle.check(
                        new InetSocketAddress(address, 50_001), minute, answer));
        IO.println("a minute later      "
                + puzzle.check(mine, minute + 1, answer));
    }

    static String run(Puzzle puzzle, int bits, InetAddress address, long minute) {
        long attempts = 0, client = 0, server = 0;
        for (int port = 1; port <= PUZZLES; port++) {
            InetSocketAddress from = new InetSocketAddress(address, port);
            byte[] question = puzzle.question(from, minute);
            long t0 = System.nanoTime();
            long answer = Puzzle.solve(question, bits);
            long t1 = System.nanoTime();
            if (!puzzle.check(from, minute, answer)) {
                throw new IllegalStateException("wrong answer");
            }
            server += System.nanoTime() - t1;
            client += t1 - t0;
            attempts += answer + 1;
        }
        return "%4d %,10d %8.2f ms %8.3f ms".formatted(bits, attempts / PUZZLES,
                client / 1e6 / PUZZLES, server / 1e6 / PUZZLES);
    }
}
