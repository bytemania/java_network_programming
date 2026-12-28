package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Tests FairServer. The book's program FairServerTest is a measurement, not a JUnit test. */
@Timeout(30)
class FairServerAnswersTest {

    private final List<AutoCloseable> open = new ArrayList<>();

    @AfterEach
    void close() throws Exception {
        for (AutoCloseable c : open) {
            c.close();
        }
    }

    private FairServer server(FairServer.Lines lines) throws IOException {
        FairServer server = new FairServer(lines);
        open.add(server.listener);
        return server;
    }

    /** Connects and sends the name of the client. */
    private Socket connect(FairServer server, String name) throws IOException {
        Socket s = new Socket(InetAddress.getLoopbackAddress(),
                server.listener.getLocalPort());
        s.setSoTimeout(10_000);
        open.add(s);
        new DataOutputStream(s.getOutputStream()).writeUTF(name);
        return s;
    }

    private static void send(Socket s, int requests) throws IOException {
        ByteBuffer batch = ByteBuffer.allocate(requests * 8);
        for (long i = 0; i < requests; i++) {
            batch.putLong(i);
        }
        s.getOutputStream().write(batch.array());
    }

    /** Milliseconds until a polite client is answered, behind 400 greedy requests. */
    private long politeWait(FairServer.Lines lines) throws IOException {
        FairServer server = server(lines);
        Socket greedy = connect(server, "greedy");
        send(greedy, 400);
        new DataInputStream(greedy.getInputStream()).readLong();    // they have arrived
        Socket polite = connect(server, "polite");
        long start = System.nanoTime();
        send(polite, 1);
        new DataInputStream(polite.getInputStream()).readLong();
        return (System.nanoTime() - start) / 1_000_000;
    }

    @ParameterizedTest
    @EnumSource(FairServer.Lines.class)
    void everyRequestIsAnswered(FairServer.Lines lines) throws IOException {
        Socket s = connect(server(lines), "a");
        send(s, 50);
        DataInputStream in = new DataInputStream(s.getInputStream());
        long sum = 0;
        for (int i = 0; i < 50; i++) {
            sum += in.readLong();              // four workers: the order is not fixed
        }
        assertThat(sum).isEqualTo(49 * 50 / 2);
    }

    @Test
    void withOneLineThePoliteClientWaitsForAllTheGreedyRequests() throws IOException {
        // 400 requests of 5 ms on four workers are at least half a second.
        assertThat(politeWait(FairServer.Lines.ONE_FOR_ALL)).isGreaterThan(300);
    }

    @ParameterizedTest
    @EnumSource(value = FairServer.Lines.class, names = {"PER_CONNECTION", "PER_CLIENT"})
    void withALineOfItsOwnThePoliteClientIsServedSoon(FairServer.Lines lines)
            throws IOException {
        assertThat(politeWait(lines)).isLessThan(200);
    }

    @Test
    void aClientThatOverflowsItsLineIsHungUp() throws IOException {
        Socket s = connect(server(FairServer.Lines.PER_CLIENT), "greedy");
        send(s, 3_000);                        // a line holds 1000
        DataInputStream in = new DataInputStream(s.getInputStream());
        int answers = 0;
        try {
            while (true) {
                in.readLong();
                answers++;
            }
        } catch (IOException e) {
            // end of the stream, or a reset
        }
        assertThat(answers).isLessThan(3_000);
    }
}
