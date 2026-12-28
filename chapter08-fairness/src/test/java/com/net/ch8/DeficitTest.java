package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeficitTest {

    @Test
    void creditThatDoesNotCoverAMessageIsSaved() {
        Deficit.Client a = new Deficit.Client(1500, 1);
        Deficit.turn(a, 500);
        Deficit.turn(a, 500);
        assertThat(a.sent).isZero();
        assertThat(a.credit).isEqualTo(1000);
        Deficit.turn(a, 500);
        assertThat(a.sent).isEqualTo(1500);
        assertThat(a.credit).isZero();
    }

    @Test
    void severalSmallMessagesFitIntoOneTurn() {
        Deficit.Client c = new Deficit.Client(100, 1);
        Deficit.turn(c, 500);
        assertThat(c.sent).isEqualTo(500);
    }

    @Test
    void aCreditSmallerThanTheMessageStillGivesAFairShareInTheLongRun() {
        Deficit.Client c = new Deficit.Client(700, 1);
        for (int i = 0; i < 700; i++) {
            Deficit.turn(c, 500);
        }
        assertThat(c.sent).isEqualTo(700 * 500);
    }

    @Test
    void printsTheSharesOfTheThreeRuns() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            Deficit.main();
        } finally {
            System.setOut(console);
        }
        assertThat(bytes.toString().replace(',', '.').lines()).containsExactlyElementsOf(List.of(
                "one message per turn    A 71.4 %  B 23.8 %  C  4.8 %",
                "500 bytes per turn      A 33.3 %  B 33.3 %  C 33.3 %",
                "C has weight 2          A 25.0 %  B 25.0 %  C 50.0 %"));
    }
}
