package com.net.ch12;

import java.net.InetAddress;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

/** A number of places, and only a few of them for each client. */
final class Places {

    private final int total, each;
    private final Map<String, Integer> taken = new HashMap<>();
    private int open;

    Places(int total, int each) {
        this.total = total;
        this.each = each;
    }

    /** Takes a place, or says no. Never waits. */
    synchronized boolean enter(String client) {
        int mine = taken.getOrDefault(client, 0);
        if (open == total || mine == each) {
            return false;
        }
        taken.put(client, mine + 1);
        open++;
        return true;
    }

    /** Gives back a place that this client has taken. */
    synchronized void leave(String client) {
        int mine = taken.remove(client);
        if (mine > 1) {
            taken.put(client, mine - 1);
        }
        open--;
    }

    /** The IPv4 address, or the first 64 bits of the IPv6 address. */
    static String name(InetAddress address) {
        byte[] b = address.getAddress();
        return HexFormat.of().formatHex(b, 0, b.length == 4 ? 4 : 8);
    }

    static void main() {
        for (int each : new int[] {20, 4}) {
            Places places = new Places(20, each);
            int attacker = come(places, "2001:db8:1:2::", 100);
            int customers = come(places, "192.0.2.", 10);
            IO.println(("%2d places for each client: the attacker has %2d, "
                    + "%2d of 10 customers get in").formatted(each, attacker, customers));
        }
    }

    /** Connects from many addresses that begin alike; returns how many get in. */
    static int come(Places places, String network, int addresses) {
        int in = 0;
        for (int i = 1; i <= addresses; i++) {
            if (places.enter(name(InetAddress.ofLiteral(network + i)))) {
                in++;
            }
        }
        return in;
    }
}
