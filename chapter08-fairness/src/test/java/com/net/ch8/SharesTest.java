package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import org.junit.jupiter.api.Test;

class SharesTest {

    @Test
    void smallWishesAreMetAndTheRestIsDividedEqually() {
        assertThat(Shares.maxMin(new double[] {1, 2, 6, 20})).containsExactly(1, 2, 4.5, 4.5);
    }

    @Test
    void askingForMoreDoesNotHelp() {
        assertThat(Shares.maxMin(new double[] {1, 2, 6, 1_000}))
                .containsExactly(1, 2, 4.5, 4.5);
    }

    @Test
    void nobodyGetsMoreThanItWantsEvenIfSomethingIsLeft() {
        assertThat(Shares.maxMin(new double[] {1, 2, 3})).containsExactly(1, 2, 3);
    }

    @Test
    void equalWishesGetEqualShares() {
        assertThat(Shares.maxMin(new double[] {20, 20, 20, 20})).containsExactly(3, 3, 3, 3);
    }

    @Test
    void theIndexIsOneForFairSharesAndOneOverNWhenOneGetsEverything() {
        double[] fair = {1, 2, 4.5, 4.5};
        assertThat(Shares.jain(fair, fair)).isCloseTo(1, within(1e-12));
        assertThat(Shares.jain(new double[] {0, 0, 0, 12}, fair)).isCloseTo(0.25, within(1e-12));
    }

    @Test
    void printsTheThreeWaysToShare() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            Shares.main();
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().replace(',', '.').lines().toList();
        assertThat(lines).hasSize(4);
        assertThat(lines.get(1)).startsWith("greedy client first").endsWith("index 0.25");
        assertThat(lines.get(2)).contains("sum  9.0").endsWith("index 0.96");
        assertThat(lines.get(3)).contains("sum 12.0").endsWith("index 1.00");
    }
}
