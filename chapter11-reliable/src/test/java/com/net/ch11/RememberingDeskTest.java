package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(20)
class RememberingDeskTest {

    @Test
    void theSameNumberGetsTheOldReceiptAndCostsNothing() throws IOException {
        try (CashDesk desk = new RememberingDesk(0)) {
            assertThat(desk.pay(1, 320)).isEqualTo(1);
            assertThat(desk.pay(1, 320)).isEqualTo(1);
            assertThat(desk.pay(2, 320)).isEqualTo(2);
            assertThat(desk.charged()).isEqualTo(640);
        }
    }

    @Test
    void aLostAnswerIsGivenAgain() throws IOException {
        var losses = new java.util.ArrayDeque<>(java.util.List.of(
                LossyLink.Loss.ANSWER, LossyLink.Loss.NONE));
        try (CashDesk desk = new RememberingDesk(0);
                LossyLink link = new LossyLink(desk.port(), losses::remove)) {
            org.assertj.core.api.Assertions.assertThatThrownBy(
                    () -> UnknownResult.pay(link.port(), 7, 320, 2_000))
                    .isInstanceOf(IOException.class);

            assertThat(UnknownResult.pay(link.port(), 7, 320, 2_000)).isEqualTo(1);
            assertThat(desk.charged()).isEqualTo(320);
        }
    }

    @Test
    void theMistakeTwoTriesAtTheSameTimeBothPay() throws Exception {
        try (CashDesk desk = new RememberingDesk(300);
                ExecutorService tries = Executors.newFixedThreadPool(2)) {
            Future<Long> first = tries.submit(() -> desk.pay(1, 320));
            Future<Long> second = tries.submit(() -> desk.pay(1, 320));
            first.get();
            second.get();

            assertThat(desk.charged()).isEqualTo(640);       // OnceDesk will repair this
        }
    }
}
