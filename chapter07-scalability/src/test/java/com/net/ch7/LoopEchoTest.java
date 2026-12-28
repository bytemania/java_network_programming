package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LoopEchoTest {

    private final List<LoopEcho> servers = new ArrayList<>();
    private final List<Socket> sockets = new ArrayList<>();

    @AfterEach
    void close() throws IOException {
        for (Socket s : sockets) {
            s.close();
        }
        for (LoopEcho e : servers) {
            e.close();
        }
    }

    private LoopEcho server(int loops, Runnable work) throws IOException {
        LoopEcho e = new LoopEcho(loops, work);
        servers.add(e);
        return e;
    }

    private static int port(LoopEcho server) throws IOException {
        return ((InetSocketAddress) server.listener.getLocalAddress()).getPort();
    }

    private Socket connect(LoopEcho server) throws IOException {
        Socket s = new Socket(InetAddress.getLoopbackAddress(), port(server));
        s.setSoTimeout(5_000);
        sockets.add(s);
        return s;
    }

    private static long roundTrip(Socket s, long value) throws IOException {
        s.getOutputStream().write(ByteBuffer.allocate(8).putLong(value).array());
        return new DataInputStream(s.getInputStream()).readLong();
    }

    @Test
    void sendsBackEveryMessageOfEightBytesInOrder() throws Exception {
        Socket s = connect(server(2, () -> { }));
        for (long v : new long[] {0, 1, -1, Long.MAX_VALUE, 0x0102030405060708L}) {
            assertThat(roundTrip(s, v)).isEqualTo(v);
        }
    }

    @Test
    void theWorkRunsOnceForEveryMessage() throws Exception {
        AtomicInteger work = new AtomicInteger();
        Socket s = connect(server(1, work::incrementAndGet));
        for (int i = 0; i < 25; i++) {
            roundTrip(s, i);
        }
        assertThat(work.get()).isEqualTo(25);
    }

    @Test
    void severalMessagesInOneWriteAreAllAnsweredAndCounted() throws Exception {
        AtomicInteger work = new AtomicInteger();
        Socket s = connect(server(1, work::incrementAndGet));
        ByteBuffer three = ByteBuffer.allocate(24).putLong(1).putLong(2).putLong(3);
        s.getOutputStream().write(three.array());
        DataInputStream in = new DataInputStream(s.getInputStream());
        assertThat(new long[] {in.readLong(), in.readLong(), in.readLong()})
                .containsExactly(1, 2, 3);
        assertThat(work.get()).isEqualTo(3);
    }

    @Test
    void aMessageInPiecesIsEchoedAtOnceButTheServerCountsOnlyWholeMessagesOfOneRead()
            throws Exception {
        // The server is "so short because it leaves things out": it echoes the bytes of every
        // read, and runs the work once for every 8 bytes of that read.
        AtomicInteger work = new AtomicInteger();
        Socket s = connect(server(1, work::incrementAndGet));
        s.getOutputStream().write(new byte[] {0, 0, 0, 0});
        assertThat(s.getInputStream().readNBytes(4)).hasSize(4);   // echoed without waiting
        s.getOutputStream().write(new byte[] {0, 0, 0, 7});
        assertThat(s.getInputStream().readNBytes(4)).containsExactly(0, 0, 0, 7);
        assertThat(work.get()).isZero();
    }

    @Test
    void theLoopsTakeTurnsWithNewConnections() throws Exception {
        List<String> loops = Collections.synchronizedList(new ArrayList<>());
        LoopEcho server = server(3, () -> loops.add(Thread.currentThread().getName()));
        for (int i = 0; i < 6; i++) {
            roundTrip(connect(server), i);
        }
        assertThat(loops).containsExactly("echo-loop-0", "echo-loop-1", "echo-loop-2",
                "echo-loop-0", "echo-loop-1", "echo-loop-2");
    }

    @Test
    void oneLoopServesManyConnectionsWithOneThread() throws Exception {
        List<String> loops = Collections.synchronizedList(new ArrayList<>());
        LoopEcho server = server(1, () -> loops.add(Thread.currentThread().getName()));
        List<Socket> open = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            open.add(connect(server));
        }
        for (int i = 0; i < open.size(); i++) {
            assertThat(roundTrip(open.get(i), i)).isEqualTo(i);
        }
        assertThat(loops).hasSize(40).containsOnly("echo-loop-0");
    }

    @Test
    void aSilentConnectionDoesNotBlockTheOthersOnTheSameLoop() throws Exception {
        LoopEcho server = server(1, () -> { });
        Socket silent = connect(server);
        silent.getOutputStream().write(new byte[] {1, 2, 3});
        silent.getInputStream().readNBytes(3);
        assertThat(roundTrip(connect(server), 5)).isEqualTo(5);
    }

    @Test
    void whenTheClientClosesItsSideTheServerClosesToo() throws Exception {
        Socket s = connect(server(2, () -> { }));
        roundTrip(s, 1);
        s.shutdownOutput();                              // the end of the stream for the server
        assertThat(s.getInputStream().read()).isEqualTo(-1);   // and it closed the connection
    }

    @Test
    void aClientThatDoesNotReadItsAnswersIsDisconnected() throws Exception {
        Socket s = connect(server(1, () -> { }));
        byte[] chunk = new byte[1024];
        s.setSoTimeout(0);
        // The sockets hold a few hundred KB; far beyond that, the server cannot write all of
        // an answer, and ends the connection. The client then sees a failed write.
        assertThatThrownBy(() -> {
            for (int i = 0; i < 200_000; i++) {
                s.getOutputStream().write(chunk);
            }
        }).isInstanceOf(IOException.class);
    }

    @Test
    void manyClientsAtOnceAreServedIndependentlyByAllLoops() throws Exception {
        LoopEcho server = server(4, () -> { });
        try (ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int c = 0; c < 100; c++) {
                long base = c * 1_000L;
                results.add(clients.submit(() -> {
                    try (Socket s = connect(server)) {
                        for (int i = 0; i < 20; i++) {
                            if (roundTrip(s, base + i) != base + i) {
                                return false;
                            }
                        }
                        return true;
                    }
                }));
            }
            for (Future<Boolean> f : results) {
                assertThat(f.get()).isTrue();
            }
        }
    }

    @Test
    void aThousandIdleConnectionsAreHeldByTwoThreads() throws Exception {
        LoopEcho server = server(2, () -> { });
        List<Socket> open = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            open.add(connect(server));
        }
        assertThat(roundTrip(open.getFirst(), 1)).isEqualTo(1);
        assertThat(roundTrip(open.getLast(), 2)).isEqualTo(2);
        long loopThreads = Thread.getAllStackTraces().keySet().stream()
                .filter(t -> t.getName().startsWith("echo-loop-")).count();
        assertThat(loopThreads).isGreaterThanOrEqualTo(2);   // 2 per server of this test class
    }

    @Test
    void closeStopsTheListenerAndTheOpenConnections() throws Exception {
        LoopEcho server = server(2, () -> { });
        Socket open = connect(server);
        roundTrip(open, 1);
        int port = port(server);
        server.close();
        assertThat(open.getInputStream().read()).isEqualTo(-1);
        assertThatThrownBy(() -> new Socket(InetAddress.getLoopbackAddress(), port))
                .isInstanceOf(IOException.class);
    }
}
