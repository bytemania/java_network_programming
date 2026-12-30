package com.net.ch11;

import java.io.IOException;
import java.util.Random;

/** 500 payments of one cent over a bad link, with three kinds of client and desk. */
public class ThreeWays {

    static final int PAYMENTS = 500;

    static void main() throws IOException {
        run("one try", new CashDesk(0), 1);
        run("up to 10 tries", new CashDesk(0), 10);
        run("10 tries and memory", new RememberingDesk(0), 10);
    }

    /** All the payments, one after the other, over one bad link; closes the desk. */
    static void run(String name, CashDesk desk, int tries) throws IOException {
        Random random = new Random(11);
        try (desk; LossyLink link = new LossyLink(desk.port(), () -> loss(random))) {
            int receipts = 0;
            for (int number = 1; number <= PAYMENTS; number++) {
                if (payWithRetry(link.port(), number, tries)) {
                    receipts++;
                }
            }
            IO.println("%-20s  customers with a receipt %d, cents taken %d".formatted(
                    name, receipts, desk.charged()));
        }
    }

    /** The number stays the same in each try. That is the whole trick. */
    static boolean payWithRetry(int port, long number, int tries) {
        for (int i = 0; i < tries; i++) {
            try {
                UnknownResult.pay(port, number, 1, 1_000);
                return true;
            } catch (IOException e) {
                // unknown result: try again (a real client waits first)
            }
        }
        return false;
    }

    /** A tenth of the requests and a tenth of the answers are lost. */
    static LossyLink.Loss loss(Random random) {
        return switch (random.nextInt(10)) {
            case 0 -> LossyLink.Loss.REQUEST;
            case 1 -> LossyLink.Loss.ANSWER;
            default -> LossyLink.Loss.NONE;
        };
    }
}
