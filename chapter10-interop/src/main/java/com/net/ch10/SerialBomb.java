package com.net.ch10;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A small message that keeps the reader busy: sets inside sets. */
public class SerialBomb {

    static void main() throws Exception {
        read(bomb(18), null);                                 // warm up
        for (int depth = 18; depth <= 26; depth += 2) {
            byte[] bytes = bomb(depth);
            IO.println("depth %d  %5d bytes  %6d ms".formatted(depth, bytes.length,
                    read(bytes, null)));
        }
        try {
            read(bomb(26), ObjectInputFilter.Config.createFilter("maxdepth=10"));
        } catch (IOException e) {
            IO.println("maxdepth=10: " + e.getMessage());
        }
    }

    /** Each level has two sets, and both contain both sets of the next level. */
    static byte[] bomb(int depth) throws IOException {
        Set<Object> root = new HashSet<>();
        Set<Object> a = root;
        Set<Object> b = new HashSet<>();
        for (int i = 0; i < depth; i++) {
            Set<Object> nextA = new HashSet<>(Set.of("x"));   // makes the two unequal
            Set<Object> nextB = new HashSet<>();
            a.addAll(List.of(nextA, nextB));
            b.addAll(List.of(nextA, nextB));
            a = nextA;
            b = nextB;
        }
        return SerialBytes.write(root);
    }

    /** Reads the message, and returns how many milliseconds that took. */
    static long read(byte[] bytes, ObjectInputFilter filter) throws Exception {
        try (ObjectInputStream in = new ObjectInputStream(
                new ByteArrayInputStream(bytes))) {
            if (filter != null) {
                in.setObjectInputFilter(filter);
            }
            long start = System.nanoTime();
            in.readObject();
            return (System.nanoTime() - start) / 1_000_000;
        }
    }
}
