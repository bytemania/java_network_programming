package com.net.ch8;

import java.util.Arrays;

/** How TCP connections find their shares of a line. A simulation. */
final class TcpShares {

    static final double LINE = 100;                // what the line can carry

    static void main() {
        IO.println("two connections, one starts late");
        simulate(new double[] {90, 1});
        IO.println("client A opens four connections, client B one");
        simulate(new double[] {20, 20, 20, 20, 1});
    }

    static void simulate(double[] rate) {
        int others = rate.length - 1;              // the last one belongs to B
        double sumA = 0, sumB = 0;
        for (int t = 0; t <= 1_000; t++) {
            if (t % 40 == 0 && t <= 200) {
                IO.println("  t=%3d  A %5.1f  B %5.1f".formatted(t,
                        Arrays.stream(rate, 0, others).sum(), rate[others]));
            }
            if (t > 400) {
                sumA += Arrays.stream(rate, 0, others).sum();
                sumB += rate[others];
            }
            boolean full = Arrays.stream(rate).sum() > LINE;
            for (int i = 0; i < rate.length; i++) {
                rate[i] = full ? rate[i] / 2 : rate[i] + 1;
            }
        }
        IO.println("  later, on average: A %.0f %%, B %.0f %%".formatted(
                100 * sumA / (sumA + sumB), 100 * sumB / (sumA + sumB)));
    }
}
