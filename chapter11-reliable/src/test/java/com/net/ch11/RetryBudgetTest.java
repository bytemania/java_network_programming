package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class RetryBudgetTest {

    @Test
    void startsWithTenCoinsAndNeverHasMore() {
        RetryBudget budget = new RetryBudget();
        for (int i = 0; i < 1_000; i++) {
            budget.request();                                // saves nothing above ten
        }
        for (int i = 0; i < 10; i++) {
            assertThat(budget.mayRetry()).isTrue();
        }
        assertThat(budget.mayRetry()).isFalse();
    }

    @Test
    void aboutTenRequestsPayForOneRetry() {
        RetryBudget budget = new RetryBudget();
        while (budget.mayRetry()) {
            // spend all ten
        }
        for (int i = 0; i < 9; i++) {
            budget.request();
        }
        assertThat(budget.mayRetry()).isFalse();
        budget.request();
        budget.request();                  // ten tenths are a little less than one, as a double
        assertThat(budget.mayRetry()).isTrue();
    }

    @Test
    void printsTheTableOfTheBook() {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            RetryBudget.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "failures   three tries: load, success     with a budget: load, success",
                "      1%                1.01, 100.00%                1.01, 100.00%",
                "      5%                1.05,  99.99%                1.05,  99.99%",
                "     50%                1.75,  87.59%                1.10,  54.91%",
                "    100%                3.00,   0.00%                1.10,   0.00%");
    }
}
