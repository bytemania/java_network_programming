package com.net.ch11;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;

/** The first request with a number works. All others wait for its answer. */
class OnceDesk extends CashDesk {

    private final Map<Long, CompletableFuture<Long>> answers =
            new ConcurrentHashMap<>();

    OnceDesk(int bankMillis) throws IOException {
        super(bankMillis);
    }

    @Override
    long pay(long number, int cents) throws IOException {
        CompletableFuture<Long> mine = new CompletableFuture<>();
        CompletableFuture<Long> first = answers.putIfAbsent(number, mine);
        if (first == null) {
            try {
                mine.complete(charge(cents));
            } catch (IOException e) {
                answers.remove(number);              // not charged: a later try may
                mine.completeExceptionally(e);       // work
            }
            first = mine;
        }
        try {
            return first.join();
        } catch (CompletionException e) {
            throw new IOException("payment failed", e);
        }
    }
}
