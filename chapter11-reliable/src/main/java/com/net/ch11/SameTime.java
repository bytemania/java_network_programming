package com.net.ch11;

import java.io.IOException;

/** The bank needs 350 ms, but the client asks again after 100 ms. */
public class SameTime {

    static final int BANK = 350;

    static void main() throws Exception {
        try (CashDesk looksFirst = new RememberingDesk(BANK);
                CashDesk once = new OnceDesk(BANK)) {
            run(looksFirst);
            run(once);
        }
    }

    /** Up to ten tries with the same number, each with a patience of 100 ms. */
    static void run(CashDesk desk) throws Exception {
        IO.println(desk.getClass().getSimpleName());
        for (int i = 1; i <= 10; i++) {
            try {
                long receipt = UnknownResult.pay(desk.port(), 1, 320, 100);
                IO.println("  try %d: receipt %d".formatted(i, receipt));
                break;
            } catch (IOException e) {
                IO.println("  try %d: %s".formatted(i, e.getMessage()));
            }
        }
        Thread.sleep(BANK);                          // let the other tries end
        IO.println("  cents taken: " + desk.charged());
    }
}
