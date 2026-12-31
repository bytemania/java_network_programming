package com.net.ch11;

import java.io.IOException;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/** Pays over a bad link with impatient clients, and then checks the cash box. */
public class Storm {

    static final int PAYMENTS = 20, SEEDS = 20, BANK = 20;

    static void main() throws Exception {
        int wrongFirst = 0;
        int wrongSecond = 0;
        for (int seed = 1; seed <= SEEDS; seed++) {
            wrongFirst += check(seed, new RememberingDesk(BANK));
            wrongSecond += check(seed, new OnceDesk(BANK));
        }
        IO.println("wrong runs, of %d: RememberingDesk %d, OnceDesk %d".formatted(
                SEEDS, wrongFirst, wrongSecond));
    }

    /** The rule: at the end, each payment was taken exactly once. */
    static int check(int seed, CashDesk desk) throws Exception {
        try (desk; LossyLink link = new LossyLink(desk.port(), lossFrom(seed))) {
            try (ExecutorService clients =
                         Executors.newVirtualThreadPerTaskExecutor()) {
                for (int number = 1; number <= PAYMENTS; number++) {
                    Random random = new Random(1_000L * seed + number);
                    long n = number;
                    clients.submit(() -> payUntilReceipt(link.port(), n, random));
                }
            }                                        // waits for all clients
            Thread.sleep(2 * BANK);                  // and for the last tries
            if (desk.charged() == PAYMENTS) {
                return 0;
            }
            if (seed <= 3 || desk instanceof OnceDesk) {     // else too many
                IO.println("seed %d, %s: %d payments, %d cents taken".formatted(seed,
                        desk.getClass().getSimpleName(), PAYMENTS, desk.charged()));
            }
            return 1;
        }
    }

    /** An impatient client: it waits 10 to 49 ms, and asks again with the same number. */
    static void payUntilReceipt(int port, long number, Random random) {
        while (true) {
            try {
                UnknownResult.pay(port, number, 1, 10 + random.nextInt(40));
                return;
            } catch (IOException e) {
                // unknown result: try again
            }
        }
    }

    /** The losses of one run: the same seed gives the same decisions. */
    static Supplier<LossyLink.Loss> lossFrom(int seed) {
        Random random = new Random(seed);
        return () -> ThreeWays.loss(random);
    }
}
