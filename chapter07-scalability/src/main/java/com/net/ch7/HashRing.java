package com.net.ch7;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Map;
import java.util.TreeMap;
import org.bouncycastle.crypto.macs.SipHash;
import org.bouncycastle.crypto.params.KeyParameter;

/** Finds the server for a client. A new server takes over only its own share. */
final class HashRing {

    private final TreeMap<Long, String> ring = new TreeMap<>();
    private final KeyParameter key;              // secret: see the text
    private final int points;                    // how often a server is on the ring

    HashRing(byte[] key, int points) {
        this.key = new KeyParameter(key);
        this.points = points;
    }

    void add(String server) {
        for (int i = 0; i < points; i++) {
            ring.put(hash(server + "#" + i), server);
        }
    }

    /** The first point at or after the client's hash; after the last, the first. */
    String find(String client) {
        Map.Entry<Long, String> e = ring.ceilingEntry(hash(client));
        return (e != null ? e : ring.firstEntry()).getValue();
    }

    long hash(String text) {
        byte[] b = text.getBytes(StandardCharsets.UTF_8);
        SipHash mac = new SipHash();             // SipHash-2-4, 64 bits
        mac.init(key);
        mac.update(b, 0, b.length);
        return mac.doFinal();
    }

    static byte[] newKey() {
        byte[] key = new byte[16];
        new SecureRandom().nextBytes(key);
        return key;
    }
}
