package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(90)
class CompareDesignsTest {

    private static long millis(Runnable work) {
        long start = System.nanoTime();
        work.run();
        return (System.nanoTime() - start) / 1_000_000;
    }

    @Test
    void onlyEveryThousandthMessageIsSlow() {
        Runnable work = CompareDesigns.work(true);
        for (int round = 0; round < 2; round++) {
            long fast = millis(() -> {
                for (int i = 0; i < 999; i++) {
                    work.run();
                }
            });
            assertThat(fast).isLessThan(20);
            assertThat(millis(work)).isGreaterThanOrEqualTo(20);
        }
    }

    @Test
    void withoutSlowMessagesNoneWaits() {
        Runnable work = CompareDesigns.work(false);
        assertThat(millis(() -> {
            for (int i = 0; i < 5_000; i++) {
                work.run();
            }
        })).isLessThan(20);
    }

    @Test
    void measuresFourDesignsInBothRounds() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            CompareDesigns.main(new String[] {"1000", "1"});
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(10);
        assertThat(lines.get(0)).isEqualTo("no slow messages");
        assertThat(lines.get(5)).isEqualTo("one message in 1000 waits for 20 ms");
        List<String> designs =
                List.of("one loop", "four loops", "platform threads", "virtual threads");
        for (int i = 0; i < 4; i++) {
            for (int first : new int[] {1, 6}) {
                assertThat(lines.get(first + i))
                        .startsWith("  " + designs.get(i))
                        .contains("median", "90 %", "99 %");
            }
        }
    }
}
