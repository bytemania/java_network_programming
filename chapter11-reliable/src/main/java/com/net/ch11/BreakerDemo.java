package com.net.ch11;

/** The server is down from second 2 to second 7. The clock is only a variable. */
public class BreakerDemo {

    static long now;

    static void main() {
        Breaker breaker = new Breaker(3, 2_000, () -> now);
        Breaker.State before = breaker.state();
        int sent = 0;
        int useless = 0;
        int refused = 0;
        for (now = 0; now < 10_000; now += 100) {    // ten requests per second
            boolean up = now < 2_000 || now >= 7_000;
            if (!breaker.allows()) {
                refused++;                           // no waiting, no load
                continue;
            }
            if (breaker.state() == Breaker.State.HALF_OPEN) {
                IO.println("%5d ms  HALF_OPEN, one test".formatted(now));
            }
            sent++;
            if (up) {
                breaker.success();
            } else {
                useless++;
                breaker.failure();
            }
            if (breaker.state() != before) {
                before = breaker.state();
                IO.println("%5d ms  %s".formatted(now, before));
            } else if (before == Breaker.State.OPEN) {
                IO.println("%5d ms  OPEN again".formatted(now));
            }
        }
        IO.println("sent %d, to a dead server %d, refused at once %d".formatted(
                sent, useless, refused));
    }
}
