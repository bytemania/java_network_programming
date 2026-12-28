package com.net.ch6;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Set;

/** Lends direct buffers of one size. At most max buffers exist at any time. */
final class BufferPool {

    private final int size, max;
    private final Deque<ByteBuffer> free = new ArrayDeque<>();
    private final Set<ByteBuffer> lent =
            Collections.newSetFromMap(new IdentityHashMap<>());

    BufferPool(int size, int max) {
        this.size = size;
        this.max = max;
    }

    /** Returns an empty buffer, or null when all of them are in use. */
    synchronized ByteBuffer take() {
        ByteBuffer b = free.pollFirst();         // the last one used: still cached
        if (b == null) {
            if (lent.size() == max) {
                return null;
            }
            b = ByteBuffer.allocateDirect(size);
        }
        lent.add(b);
        return b;
    }

    synchronized void give(ByteBuffer b) {
        if (!lent.remove(b)) {
            throw new IllegalStateException("not lent, or given back twice");
        }
        free.addFirst(b.clear());
    }

    synchronized int lent() {
        return lent.size();
    }

    synchronized int total() {
        return lent.size() + free.size();
    }
}
