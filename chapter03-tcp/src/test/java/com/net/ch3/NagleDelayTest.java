package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import org.junit.jupiter.api.Test;

class NagleDelayTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    @Test
    void allFourConfigurationsCompleteWithOrderedPercentiles() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Thread.ofVirtual().start(() -> NagleDelay.answer(listener));
            InetSocketAddress at = new InetSocketAddress(LOOPBACK, listener.getLocalPort());
            for (boolean noDelay : new boolean[] {false, true}) {
                for (boolean split : new boolean[] {true, false}) {
                    NagleDelay.Result r = NagleDelay.measure(at, noDelay, split, 20);

                    assertThat(r.noDelay()).isEqualTo(noDelay);
                    assertThat(r.split()).isEqualTo(split);
                    assertThat(r.medianMicros()).isPositive();
                    assertThat(r.p90Micros()).isGreaterThanOrEqualTo(r.medianMicros());
                }
            }
        }
    }

    @Test
    void noDelayWithSplitWritesIsNotSlowerThanTheDelayedAckStall() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Thread.ofVirtual().start(() -> NagleDelay.answer(listener));
            InetSocketAddress at = new InetSocketAddress(LOOPBACK, listener.getLocalPort());

            NagleDelay.Result r = NagleDelay.measure(at, true, true, 50);

            assertThat(r.medianMicros()).isLessThan(40_000);   // far below a 200 ms stall
        }
    }

    @Test
    void resultIsFormattedLikeTheBook() {
        assertThat(new NagleDelay.Result(false, true, 191, 284).toString())
                .isEqualTo("TCP_NODELAY=false two writes  median  0.191 ms  p90  0.284 ms");
        assertThat(new NagleDelay.Result(true, false, 50, 70).toString())
                .isEqualTo("TCP_NODELAY=true  one write   median  0.050 ms  p90  0.070 ms");
    }
}
