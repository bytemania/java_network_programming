package com.net.ch8;

import java.util.List;

/** Three clients always have messages waiting, but of different sizes. */
final class Deficit {

    static final class Client {
        final int size;                            // bytes in each message
        final int weight;
        int credit;
        long sent;

        Client(int size, int weight) {
            this.size = size;
            this.weight = weight;
        }
    }

    static void main() {
        run("one message per turn", 0, 1);
        run("500 bytes per turn", 500, 1);
        run("C has weight 2", 500, 2);
    }

    static void run(String name, int quantum, int weightOfC) {
        List<Client> clients = List.of(
                new Client(1500, 1), new Client(500, 1), new Client(100, weightOfC));
        for (int round = 0; round < 3_000; round++) {
            for (Client c : clients) {
                if (quantum == 0) {
                    c.sent += c.size;
                } else {
                    turn(c, quantum * c.weight);
                }
            }
        }
        long all = clients.stream().mapToLong(c -> c.sent).sum();
        IO.print("%-22s".formatted(name));
        for (int i = 0; i < 3; i++) {
            double share = 100.0 * clients.get(i).sent / all;
            IO.print("  %c %4.1f %%".formatted((char) ('A' + i), share));
        }
        IO.println();
    }

    /** Deficit round robin: what is not used now is saved for the next turn. */
    static void turn(Client c, int quantum) {
        c.credit += quantum;
        while (c.credit >= c.size) {
            c.credit -= c.size;
            c.sent += c.size;                      // sends one message
        }
    }
}
