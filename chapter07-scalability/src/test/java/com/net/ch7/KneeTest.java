package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class KneeTest {

    @Test
    void theDatabaseServesOnlySoManyCallsAtATime() {
        Runnable work = Knee.database(8);
        long start = System.nanoTime();
        try (ExecutorService callers = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 24; i++) {
                callers.execute(work);
            }
        }                                        // waits for all calls
        // 24 calls on 8 places are at least three rounds of 8 ms.
        assertThat((System.nanoTime() - start) / 1_000_000).isGreaterThanOrEqualTo(24);
    }

    @Test
    void printsOneLineForEachRateUpToTheHighest() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            Knee.main(new String[] {"300", "1"});
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(4);
        for (int i = 1; i <= 3; i++) {
            assertThat(lines.get(i)).matches(" +" + i * 100 + " +[\\d.,]+ ms +[\\d.,]+ ms");
        }
    }
}
