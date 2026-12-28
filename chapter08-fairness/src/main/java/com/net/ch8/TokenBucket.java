package com.net.ch8;

/** Holds up to size tokens and gets rate new ones per second. */
final class TokenBucket {

    private final double rate, size;
    private double tokens;
    private long last;                             // time of the last refill

    TokenBucket(double rate, double size, long now) {
        this.rate = rate;
        this.size = size;
        tokens = size;                             // starts full
        last = now;
    }

    /** Takes n tokens, or nothing if there are not enough. */
    synchronized boolean tryTake(int n, long now) {
        refill(now);
        if (tokens < n) {
            return false;
        }
        tokens -= n;
        return true;
    }

    /** Always takes n tokens. Returns how many nanoseconds the caller must wait. */
    synchronized long take(int n, long now) {
        refill(now);
        tokens -= n;                               // may go below zero: a debt
        return tokens >= 0 ? 0 : (long) (-tokens / rate * 1e9);
    }

    private void refill(long now) {
        tokens = Math.min(size, tokens + (now - last) / 1e9 * rate);
        last = now;
    }

    synchronized double level() {
        return tokens;
    }
}
