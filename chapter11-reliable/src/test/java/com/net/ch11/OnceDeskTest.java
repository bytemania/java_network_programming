package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(20)
class OnceDeskTest {

    @Test
    void manyTriesAtTheSameTimePayOnceAndGetTheSameReceipt() throws Exception {
        try (CashDesk desk = new OnceDesk(200)) {
            List<Future<Long>> tries = new ArrayList<>();
            try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < 20; i++) {
                    tries.add(pool.submit(() -> desk.pay(1, 320)));
                }
            }

            for (Future<Long> one : tries) {
                assertThat(one.get()).isEqualTo(1);
            }
            assertThat(desk.charged()).isEqualTo(320);
            assertThat(desk.pay(2, 320)).isEqualTo(2);        // another number pays
        }
    }

    @Test
    void aPaymentThatFailedCanBeTriedAgain() throws Exception {
        try (CashDesk desk = new OnceDesk(200)) {
            Thread.currentThread().interrupt();               // the bank cannot be reached
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> desk.pay(1, 320))
                    .isInstanceOf(java.io.IOException.class);
            Thread.interrupted();                             // clear it
            assertThat(desk.charged()).isZero();

            assertThat(desk.pay(1, 320)).isEqualTo(1);
            assertThat(desk.charged()).isEqualTo(320);
        }
    }
}
