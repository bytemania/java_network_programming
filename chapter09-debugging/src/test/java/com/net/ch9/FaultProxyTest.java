package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.Arrays;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(20)
class FaultProxyTest {

    private static final byte[] ANSWER = "abcdefghijklmnopqrst".getBytes();

    private final InetAddress loopback = InetAddress.getLoopbackAddress();
    private ServerSocket server;

    @BeforeEach
    void startServer() throws IOException {
        server = new ServerSocket(0, 5, loopback);
        Thread.ofVirtual().start(this::answerOneClient);
    }

    @AfterEach
    void stopServer() throws IOException {
        server.close();
    }

    @Test
    void passesTheAnswerOnUnchangedWithoutAFault() throws IOException {
        assertThat(millisToRead(FaultProxy.Fault.NONE)).isLessThan(500);
    }

    @Test
    void lateHoldsTheFirstByteBack() throws IOException {
        assertThat(millisToRead(FaultProxy.Fault.LATE)).isGreaterThanOrEqualTo(500);
    }

    @Test
    void dripTakesLongerThanTheReadTimeout() throws IOException {
        // 20 bytes, 200 ms apart: no single pause reaches the timeout of one second
        assertThat(millisToRead(FaultProxy.Fault.DRIP)).isGreaterThanOrEqualTo(4_000);
    }

    @Test
    void silentLetsNothingThrough() throws IOException {
        try (FaultProxy proxy = proxy(FaultProxy.Fault.SILENT);
             Socket client = ask(proxy)) {
            assertThatThrownBy(() -> client.getInputStream().read())
                    .isInstanceOf(SocketTimeoutException.class);
        }
    }

    @Test
    void cutEndsTheStreamAfterTenBytes() throws IOException {
        try (FaultProxy proxy = proxy(FaultProxy.Fault.CUT);
             Socket client = ask(proxy)) {
            assertThat(client.getInputStream().readAllBytes())
                    .isEqualTo(Arrays.copyOf(ANSWER, 10));
        }
    }

    @Test
    void resetBreaksTheConnectionBeforeTheAnswerIsComplete() throws IOException {
        try (FaultProxy proxy = proxy(FaultProxy.Fault.RESET);
             Socket client = ask(proxy)) {
            InputStream in = client.getInputStream();
            // The reset may overtake some of the ten bytes, so only the ending is fixed
            assertThatThrownBy(in::readAllBytes)
                    .isInstanceOf(SocketException.class)
                    .hasMessageContaining("reset");
        }
    }

    @Test
    void closesEveryClientIfTheServerIsNotThere() throws IOException {
        server.close();
        try (FaultProxy proxy = proxy(FaultProxy.Fault.NONE)) {
            for (int i = 0; i < 2; i++) {        // the second shows that it still accepts
                try (Socket client = new Socket(loopback, proxy.port())) {
                    client.setSoTimeout(5_000);
                    assertThat(client.getInputStream().read()).isEqualTo(-1);
                }
            }
        }
    }

    private FaultProxy proxy(FaultProxy.Fault fault) throws IOException {
        return new FaultProxy(server.getLocalPort(), fault);
    }

    private Socket ask(FaultProxy proxy) throws IOException {
        Socket client = new Socket(loopback, proxy.port());
        client.setSoTimeout(1_000);
        client.getOutputStream().write('?');
        return client;
    }

    private long millisToRead(FaultProxy.Fault fault) throws IOException {
        try (FaultProxy proxy = proxy(fault)) {
            long start = System.nanoTime();
            try (Socket client = ask(proxy)) {
                assertThat(client.getInputStream().readNBytes(ANSWER.length))
                        .isEqualTo(ANSWER);
            }
            return (System.nanoTime() - start) / 1_000_000;
        }
    }

    private void answerOneClient() {
        try (Socket s = server.accept()) {
            s.getInputStream().read();
            s.getOutputStream().write(ANSWER);
            s.getInputStream().read();           // wait until the client has gone
        } catch (IOException e) {
            // the test is over
        }
    }
}
