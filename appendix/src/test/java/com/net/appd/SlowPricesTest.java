package com.net.appd;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class SlowPricesTest {

    @Test
    @Timeout(30)
    void everyThreeHundredthAnswerTakesThreeSeconds() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 5, loopback);
             Socket client = new Socket(loopback, listener.getLocalPort());
             Socket server = listener.accept()) {
            Thread.ofVirtual().start(() -> serve(server));
            long start = System.nanoTime();
            for (int i = 1; i < 300; i++) {
                assertThat(ask(client)).isEqualTo(42);
            }
            assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(2_000);

            start = System.nanoTime();
            assertThat(ask(client)).isEqualTo(42);
            assertThat((System.nanoTime() - start) / 1_000_000).isGreaterThanOrEqualTo(3_000);
        }
    }

    private static int ask(Socket client) throws IOException {
        client.getOutputStream().write(1);
        return client.getInputStream().read();
    }

    private static void serve(Socket server) {
        try {
            SlowPrices.answer(server);
        } catch (IOException | InterruptedException e) {
            // the test is over
        }
    }
}
