package com.net.ch7;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntUnaryOperator;

/** 1000 clients lose their server together. A simulation without a network. */
final class RetryStorm {

    static final int CLIENTS = 1_000, CAPACITY = 100;      // served in each 100 ms

    static void main() {
        Random random = new Random(7);
        simulate("wait 100, 200, 400 ... ms", n -> 1 << n);
        simulate("wait a random part of it", n -> 1 + random.nextInt(1 << n));
    }

    /** The function gives the wait, in steps of 100 ms, after n failures. */
    static void simulate(String name, IntUnaryOperator wait) {
        List<List<Integer>> steps = new ArrayList<>();     // failures of who comes
        put(steps, 0, 0, CLIENTS);
        int served = 0, attempts = 0;
        StringBuilder arrivals = new StringBuilder();
        for (int t = 0; served < CLIENTS; t++) {
            List<Integer> now = t < steps.size() ? steps.get(t) : List.of();
            attempts += now.size();
            if (t < 16) {
                arrivals.append("%5d".formatted(now.size()));
            }
            served += Math.min(CAPACITY, now.size());
            for (int i = CAPACITY; i < now.size(); i++) {  // the others fail again
                int failures = now.get(i);
                int pause = wait.applyAsInt(Math.min(failures, 6));
                put(steps, t + pause, failures + 1, 1);
            }
            if (served == CLIENTS) {
                IO.println("%s: all served after %.1f s, %d attempts%n%s".formatted(
                        name, t / 10.0, attempts, arrivals));
            }
        }
    }

    static void put(List<List<Integer>> steps, int t, int failures, int times) {
        while (steps.size() <= t) {
            steps.add(new ArrayList<>());
        }
        for (int i = 0; i < times; i++) {
            steps.get(t).add(failures);
        }
    }
}
