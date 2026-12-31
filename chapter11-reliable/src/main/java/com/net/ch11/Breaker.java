package com.net.ch11;

import java.util.function.LongSupplier;

/** Stops the requests to a server that is down, and tries it from time to time. */
class Breaker {

    enum State { CLOSED, OPEN, HALF_OPEN }

    private final int limit;
    private final long pause;
    private final LongSupplier clock;                // in milliseconds
    private State state = State.CLOSED;
    private int failures;
    private long openedAt;

    Breaker(int limit, long pause, LongSupplier clock) {
        this.limit = limit;
        this.pause = pause;
        this.clock = clock;
    }

    /** Ask before each request. After a yes, report success or failure. */
    synchronized boolean allows() {
        if (state == State.OPEN && clock.getAsLong() - openedAt >= pause) {
            state = State.HALF_OPEN;
            return true;                             // one request, as a test
        }
        return state == State.CLOSED;
    }

    /** Closes the breaker again, and forgets the failures. */
    synchronized void success() {
        failures = 0;
        state = State.CLOSED;
    }

    /** Opens after the limit of failures in a row, or when the test request fails. */
    synchronized void failure() {
        if (state == State.OPEN) {
            return;                                  // an old request reports late
        }
        failures++;
        if (state == State.HALF_OPEN || failures >= limit) {
            state = State.OPEN;
            openedAt = clock.getAsLong();
        }
    }

    synchronized State state() {
        return state;
    }
}
