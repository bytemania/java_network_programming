package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class BalancerTest {

    private final List<AutoCloseable> open = new ArrayList<>();

    @AfterEach
    void close() throws Exception {
        for (AutoCloseable c : open) {
            c.close();
        }
    }

    private BlockingEcho echo() throws IOException {
        BlockingEcho echo = new BlockingEcho(Thread.ofVirtual().factory(), () -> { });
        open.add(echo.listener);
        return echo;
    }

    private static Balancer.Backend backend(BlockingEcho echo) {
        return new Balancer.Backend(echo.listener.getLocalPort());
    }

    private Balancer balancer(boolean least, List<Balancer.Backend> backends)
            throws IOException {
        Balancer balancer = new Balancer(least, backends);
        open.add(balancer.listener);
        return balancer;
    }

    private Socket connect(Balancer balancer) throws IOException {
        Socket s = new Socket(InetAddress.getLoopbackAddress(),
                balancer.listener.getLocalPort());
        s.setSoTimeout(5_000);
        open.add(s);
        return s;
    }

    /** Sends a number and reads it back: then a server has been chosen for this client. */
    private static long roundTrip(Socket s, long value) throws IOException {
        new DataOutputStream(s.getOutputStream()).writeLong(value);
        return new DataInputStream(s.getInputStream()).readLong();
    }

    private static List<Integer> totals(Balancer balancer, List<Balancer.Backend> backends) {
        synchronized (balancer) {
            return backends.stream().map(b -> b.total).toList();
        }
    }

    private static int openConnections(Balancer balancer, Balancer.Backend b) {
        synchronized (balancer) {
            return b.open;
        }
    }

    @Test
    void theServersTakeTurns() throws IOException {
        List<Balancer.Backend> backends =
                List.of(backend(echo()), backend(echo()), backend(echo()));
        Balancer balancer = balancer(false, backends);
        for (int i = 0; i < 9; i++) {
            assertThat(roundTrip(connect(balancer), i)).isEqualTo(i);
        }
        assertThat(totals(balancer, backends)).containsExactly(3, 3, 3);
    }

    @Test
    void theServerWithTheFewestOpenConnectionsIsChosen() throws Exception {
        List<Balancer.Backend> backends = List.of(backend(echo()), backend(echo()));
        Balancer balancer = balancer(true, backends);
        roundTrip(connect(balancer), 1);                 // stays open on the first
        Socket second = connect(balancer);
        roundTrip(second, 2);                            // goes to the second
        second.close();
        while (openConnections(balancer, backends.get(1)) > 0) {
            Thread.sleep(5);
        }
        roundTrip(connect(balancer), 3);                 // the second is free again
        assertThat(totals(balancer, backends)).containsExactly(1, 2);
    }

    @Test
    void aStoppedServerIsLeftOutAndTheClientNoticesNothing() throws IOException {
        BlockingEcho gone = echo();
        List<Balancer.Backend> backends = List.of(backend(gone), backend(echo()));
        gone.listener.close();
        Balancer balancer = balancer(true, backends);    // it would be the first choice
        for (int i = 0; i < 5; i++) {
            assertThat(roundTrip(connect(balancer), i)).isEqualTo(i);
        }
        assertThat(totals(balancer, backends)).containsExactly(0, 5);
    }

    @Test
    void theClientIsClosedWhenNoServerIsLeft() throws IOException {
        BlockingEcho gone = echo();
        List<Balancer.Backend> backends = List.of(backend(gone));
        gone.listener.close();
        Socket s = connect(balancer(false, backends));
        assertThat(s.getInputStream().read()).isEqualTo(-1);
    }

    @Test
    void theEndOfTheStreamIsPassedOn() throws IOException {
        Balancer balancer = balancer(false, List.of(backend(echo())));
        Socket s = connect(balancer);
        roundTrip(s, 1);
        s.shutdownOutput();             // reaches the server, which closes its side
        assertThat(s.getInputStream().read()).isEqualTo(-1);
    }
}
