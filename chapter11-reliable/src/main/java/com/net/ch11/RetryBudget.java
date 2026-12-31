package com.net.ch11;

import java.util.Random;

/** Each request saves a tenth of a coin. Each retry costs one coin. */
public class RetryBudget {

    static final int REQUESTS = 100_000, TRIES = 3;

    private static final int COIN = 10, FULL = 10 * COIN;

    private int tenths = FULL;                       // whole numbers: ten tenths are one coin

    /** A normal request: it saves a tenth of a coin, up to ten coins. */
    void request() {
        tenths = Math.min(FULL, tenths + 1);
    }

    /** Takes one coin, if there is one. */
    boolean mayRetry() {
        if (tenths < COIN) {
            return false;
        }
        tenths -= COIN;
        return true;
    }

    static void main() {
        IO.println("failures   three tries: load, success"
                + "     with a budget: load, success");
        for (double failure : new double[] {0.01, 0.05, 0.5, 1.0}) {
            IO.println("%7.0f%%  %s  %s".formatted(failure * 100,
                    run(failure, false), run(failure, true)));
        }
    }

    /** Simulates the requests: how many reach the server for each order, and how many succeed. */
    static String run(double failure, boolean useBudget) {
        Random random = new Random(1);
        RetryBudget budget = new RetryBudget();
        int sent = 0;
        int good = 0;
        for (int i = 0; i < REQUESTS; i++) {
            budget.request();
            for (int t = 1; t <= TRIES; t++) {
                sent++;
                if (random.nextDouble() >= failure) {
                    good++;
                    break;
                }
                if (useBudget && !budget.mayRetry()) {
                    break;
                }
            }
        }
        return "%18.2f, %6.2f%%".formatted((double) sent / REQUESTS,
                100.0 * good / REQUESTS);
    }
}
