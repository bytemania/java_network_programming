package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.Socket;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Timeout(30)
class ServerTest {

    @ParameterizedTest
    @ValueSource(strings = {"platform", "virtual", "1", "2"})
    void printsItsPortServesAndReportsUntilItsInputEnds(String design) throws Exception {
        Process server = Server.start(design, 0);
        try (BufferedReader in = server.inputReader()) {
            PrintWriter out = new PrintWriter(server.outputWriter(), true);
            int port = Integer.parseInt(in.readLine());
            try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
                s.setSoTimeout(5_000);
                new DataOutputStream(s.getOutputStream()).writeLong(42);
                assertThat(new DataInputStream(s.getInputStream()).readLong()).isEqualTo(42);

                for (int i = 0; i < 2; i++) {            // every line asks for a report
                    out.println();
                    String[] numbers = in.readLine().split(" ");
                    assertThat(numbers).hasSize(2);
                    assertThat(Long.parseLong(numbers[0])).isPositive();     // KiB
                    assertThat(Integer.parseInt(numbers[1])).isPositive();   // threads
                }
            }
            out.close();                                 // the parent has ended
            assertThat(server.waitFor(10, TimeUnit.SECONDS)).isTrue();
            assertThat(server.exitValue()).isZero();
        } finally {
            server.destroyForcibly();
        }
    }

    @Test
    void anUnknownDesignEndsWithAnError() throws Exception {
        Process server = Server.start("fibers", 0);
        try {
            assertThat(server.waitFor(10, TimeUnit.SECONDS)).isTrue();
            assertThat(server.exitValue()).isNotZero();
        } finally {
            server.destroyForcibly();
        }
    }

    @Test
    void computeKeepsTheThreadBusyForAtLeastTheGivenTime() {
        long start = System.nanoTime();
        Server.compute(5_000);
        assertThat(System.nanoTime() - start).isGreaterThanOrEqualTo(5_000_000);
    }
}
