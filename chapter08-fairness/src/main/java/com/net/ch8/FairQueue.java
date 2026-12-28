package com.net.ch8;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;

/** One waiting line for every client. The clients take turns. */
final class FairQueue<T> {

    private final Map<String, Queue<T>> lines = new HashMap<>();
    private final Queue<String> turns = new ArrayDeque<>();    // clients that wait
    private final int limit;                                   // for each line

    FairQueue(int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("a line needs a place: " + limit);
        }
        this.limit = limit;
    }

    /** Returns false if the line of this client is full. */
    synchronized boolean offer(String client, T item) {
        Queue<T> line = lines.get(client);
        if (line == null) {
            line = new ArrayDeque<>();
            lines.put(client, line);
            turns.add(client);
        }
        if (line.size() == limit) {
            return false;
        }
        line.add(item);
        notify();
        return true;
    }

    /** Takes one item from the client whose turn it is. */
    synchronized T take() throws InterruptedException {
        while (turns.isEmpty()) {
            wait();
        }
        String client = turns.remove();
        Queue<T> line = lines.get(client);
        T item = line.remove();
        if (line.isEmpty()) {
            lines.remove(client);                  // no memory for idle clients
        } else {
            turns.add(client);                     // back to the end
        }
        return item;
    }
}
