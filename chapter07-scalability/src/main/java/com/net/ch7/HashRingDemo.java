package com.net.ch7;

import java.util.Arrays;

/** A fifth server is added. How many of 100,000 clients change their server? */
final class HashRingDemo {

    static final int CLIENTS = 100_000;

    static void main() {
        HashRing hashes = new HashRing(HashRing.newKey(), 0);
        int moved = 0;
        for (int c = 0; c < CLIENTS; c++) {
            long h = hashes.hash("client-" + c);
            if (Long.remainderUnsigned(h, 4) != Long.remainderUnsigned(h, 5)) {
                moved++;
            }
        }
        IO.println("hash modulo servers:   %4.1f %% move".formatted(
                moved * 100.0 / CLIENTS));

        for (int points : new int[] {1, 10, 200}) {
            HashRing ring = new HashRing(HashRing.newKey(), points);
            for (int s = 1; s <= 4; s++) {
                ring.add("server-" + s);
            }
            String[] before = new String[CLIENTS];
            for (int c = 0; c < CLIENTS; c++) {
                before[c] = ring.find("client-" + c);
            }
            ring.add("server-5");
            moved = 0;
            int[] clients = new int[6];
            for (int c = 0; c < CLIENTS; c++) {
                String now = ring.find("client-" + c);
                clients[now.charAt(7) - '0']++;
                if (!now.equals(before[c])) {
                    moved++;
                }
            }
            IO.println("ring, %3d points each: %4.1f %% move; clients %s".formatted(
                    points, moved * 100.0 / CLIENTS,
                    Arrays.toString(Arrays.copyOfRange(clients, 1, 6))));
        }
    }
}
