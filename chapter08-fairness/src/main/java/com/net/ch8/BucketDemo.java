package com.net.ch8;

/** 10 tokens per second, at most 5 saved. The clock is only simulated. */
final class BucketDemo {

    static void main() {
        TokenBucket bucket = new TokenBucket(10, 5, 0);
        IO.println(" time  requests  accepted  tokens left");
        int[] requests = {8, 2, 2, 1, 1, 0, 0, 0, 0, 8, 1, 0};   // every 100 ms
        for (int i = 0; i < requests.length; i++) {
            long now = i * 100_000_000L;
            int accepted = 0;
            for (int r = 0; r < requests[i]; r++) {
                if (bucket.tryTake(1, now)) {
                    accepted++;
                }
            }
            bucket.tryTake(0, now);                // only refills
            IO.println("%.1f s  %8d  %8d  %11.0f".formatted(
                    i / 10.0, requests[i], accepted, bucket.level()));
        }
    }
}
