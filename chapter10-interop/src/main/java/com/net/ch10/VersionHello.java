package com.net.ch10;

/** Two programs choose the highest version that both know. */
public class VersionHello {

    record Range(int lowest, int highest) {

        /** The answer of a server, or 0 if there is no common version. */
        int choose(Range offer) {
            int best = Math.min(highest, offer.highest());
            return best >= Math.max(lowest, offer.lowest()) ? best : 0;
        }
    }

    static void main() {
        Range[] clients = {new Range(1, 1), new Range(1, 2), new Range(2, 3)};
        Range[] servers = {new Range(1, 1), new Range(1, 3), new Range(3, 3)};
        IO.println("              server 1-1  server 1-3  server 3-3");
        for (Range c : clients) {
            IO.print("client %d-%d  ".formatted(c.lowest(), c.highest()));
            for (Range s : servers) {
                int v = s.choose(c);
                IO.print("%12s".formatted(v == 0 ? "none" : "version " + v));
            }
            IO.println();
        }

        Range client = new Range(1, 3);
        Range server = new Range(1, 3);
        IO.println("without an attacker: version " + server.choose(client));
        Range changed = new Range(1, 1);                      // changed on the way
        IO.println("with an attacker:    version " + server.choose(changed));
        IO.println("client compares what the server saw: "
                + (changed.equals(client) ? "same" : "different, stop"));
    }
}
