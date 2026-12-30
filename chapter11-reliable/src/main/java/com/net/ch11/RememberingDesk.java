package com.net.ch11;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Knows the numbers of old requests, and gives the old answer again. */
class RememberingDesk extends CashDesk {

    private final Map<Long, Long> answers = new ConcurrentHashMap<>();

    RememberingDesk(int bankMillis) throws IOException {
        super(bankMillis);
    }

    @Override
    long pay(long number, int cents) throws IOException {
        Long old = answers.get(number);
        if (old != null) {
            return old;                              // seen before: do not charge
        }
        long receipt = charge(cents);
        answers.put(number, receipt);
        return receipt;
    }
}
