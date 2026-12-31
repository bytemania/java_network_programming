package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class GuardedServerTest {

    @Test
    void answersACompleteRequest() throws IOException {
        try (GuardedServer server = new GuardedServer(1, 5_000);
                Socket client = connect(server)) {
            client.getOutputStream().write(new byte[GuardedServer.REQUEST]);

            assertThat(client.getInputStream().read()).isEqualTo('!');
            assertThat(client.getInputStream().read()).isEqualTo(-1);
        }
    }

    @Test
    void closesANewConnectionAtOnceWhenAllPlacesAreTaken() throws IOException {
        try (GuardedServer server = new GuardedServer(1, 30_000);
                Socket _ = connect(server);                  // takes the place
                Socket second = connect(server)) {
            second.setSoTimeout(500);                        // shorter than a read timeout

            assertThat(end(second)).isEqualTo(-1);
        }
    }

    /** The read timeout of 1 s would not end this client: it sends often enough. */
    @Test
    void theAlarmEndsASlowClientAndFreesItsPlace() throws Exception {
        try (GuardedServer server = new GuardedServer(1, 800);
                Socket slow = connect(server)) {
            long start = System.nanoTime();
            Thread drip = Thread.ofVirtual().start(() -> {
                try {
                    for (int i = 0; i < GuardedServer.REQUEST - 1; i++) {
                        slow.getOutputStream().write('x');
                        Thread.sleep(200);
                    }
                } catch (IOException | InterruptedException e) {
                    // thrown out
                }
            });
            slow.setSoTimeout(5_000);

            assertThat(end(slow)).isEqualTo(-1);

            assertThat((System.nanoTime() - start) / 1_000_000).isBetween(600L, 1_700L);
            drip.interrupt();
            try (Socket honest = connect(server)) {
                honest.getOutputStream().write(new byte[GuardedServer.REQUEST]);
                assertThat(honest.getInputStream().read()).isEqualTo('!');
            }
        }
    }

    /** -1 also for a reset, which a close with unread bytes gives. */
    private static int end(Socket s) throws IOException {
        try {
            return s.getInputStream().read();
        } catch (SocketException reset) {
            return -1;
        }
    }

    private static Socket connect(GuardedServer server) throws IOException {
        return new Socket(InetAddress.getLoopbackAddress(), server.listener.getLocalPort());
    }
}
