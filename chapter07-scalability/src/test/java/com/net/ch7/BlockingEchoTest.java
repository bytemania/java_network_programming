package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class BlockingEchoTest {

    private final List<BlockingEcho> servers = new ArrayList<>();
    private final List<Socket> sockets = new ArrayList<>();

    @AfterEach
    void close() throws IOException {
        for (Socket s : sockets) {
            s.close();
        }
        for (BlockingEcho e : servers) {
            e.listener.close();
        }
    }

    private BlockingEcho server(ThreadFactory factory, Runnable work) throws IOException {
        BlockingEcho e = new BlockingEcho(factory, work);
        servers.add(e);
        return e;
    }

    private Socket connect(BlockingEcho server) throws IOException {
        Socket s = new Socket(InetAddress.getLoopbackAddress(), server.listener.getLocalPort());
        s.setSoTimeout(5_000);
        sockets.add(s);
        return s;
    }

    private static long roundTrip(Socket s, long value) throws IOException {
        s.getOutputStream().write(ByteBuffer.allocate(8).putLong(value).array());
        return new DataInputStream(s.getInputStream()).readLong();
    }

    @Test
    void sendsBackEveryMessageOfEightBytes() throws Exception {
        BlockingEcho server = server(Thread.ofVirtual().factory(), () -> { });
        Socket s = connect(server);
        for (long v : new long[] {0, 1, -1, Long.MAX_VALUE, 0x0102030405060708L}) {
            assertThat(roundTrip(s, v)).isEqualTo(v);
        }
    }

    @Test
    void aMessageThatArrivesInPiecesIsAssembledBeforeItIsAnswered() throws Exception {
        AtomicInteger work = new AtomicInteger();
        BlockingEcho server = server(Thread.ofVirtual().factory(), work::incrementAndGet);
        Socket s = connect(server);
        byte[] message = ByteBuffer.allocate(8).putLong(42).array();
        for (byte b : message) {
            s.getOutputStream().write(b);
            s.getOutputStream().flush();
            Thread.sleep(10);
        }
        assertThat(new DataInputStream(s.getInputStream()).readLong()).isEqualTo(42);
        assertThat(work.get()).isEqualTo(1);              // once for the whole message
    }

    @Test
    void theWorkRunsOnceForEveryMessage() throws Exception {
        AtomicInteger work = new AtomicInteger();
        BlockingEcho server = server(Thread.ofVirtual().factory(), work::incrementAndGet);
        Socket s = connect(server);
        for (int i = 0; i < 25; i++) {
            roundTrip(s, i);
        }
        assertThat(work.get()).isEqualTo(25);
    }

    @Test
    void theFactoryDecidesWhetherTheThreadsArePlatformOrVirtual() throws Exception {
        for (boolean virtual : new boolean[] {false, true}) {
            List<Boolean> kinds = Collections.synchronizedList(new ArrayList<>());
            ThreadFactory factory = virtual ? Thread.ofVirtual().factory()
                    : Thread.ofPlatform().daemon().factory();
            BlockingEcho server = server(factory,
                    () -> kinds.add(Thread.currentThread().isVirtual()));
            roundTrip(connect(server), 1);
            assertThat(kinds).containsExactly(virtual);
        }
    }

    @Test
    void everyConnectionHasAThreadOfItsOwn() throws Exception {
        List<Thread> started = Collections.synchronizedList(new ArrayList<>());
        ThreadFactory factory = r -> {
            Thread t = Thread.ofVirtual().unstarted(r);
            started.add(t);
            return t;
        };
        BlockingEcho server = server(factory, () -> { });
        for (int i = 0; i < 10; i++) {
            roundTrip(connect(server), i);
        }
        assertThat(started).hasSize(10);
        assertThat(started).allMatch(Thread::isAlive);    // all ten connections are open
    }

    @Test
    void aThreadEndsWhenItsClientCloses() throws Exception {
        List<Thread> started = Collections.synchronizedList(new ArrayList<>());
        ThreadFactory factory = r -> {
            Thread t = Thread.ofVirtual().unstarted(r);
            started.add(t);
            return t;
        };
        BlockingEcho server = server(factory, () -> { });
        Socket s = connect(server);
        roundTrip(s, 1);
        s.close();
        Thread t = started.getFirst();
        assertThat(t.join(java.time.Duration.ofSeconds(5))).isTrue();   // EOF ended it
    }

    @Test
    void manyClientsAtOnceAreServedIndependently() throws Exception {
        BlockingEcho server = server(Thread.ofVirtual().factory(), () -> { });
        try (ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int c = 0; c < 50; c++) {
                long base = c * 1_000L;
                results.add(clients.submit(() -> {
                    try (Socket s = new Socket(InetAddress.getLoopbackAddress(),
                            server.listener.getLocalPort())) {
                        s.setSoTimeout(5_000);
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
    void aSlowConnectionDoesNotBlockTheOthers() throws Exception {
        BlockingEcho server = server(Thread.ofVirtual().factory(), () -> { });
        Socket stuck = connect(server);
        stuck.getOutputStream().write(new byte[] {1, 2, 3});      // never completes a message
        Socket other = connect(server);
        assertThat(roundTrip(other, 7)).isEqualTo(7);
    }

    @Test
    void aFactoryThatCannotMakeMoreThreadsClosesTheSocketAndTheServerGoesOn() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        ThreadFactory factory = r -> {
            if (calls.incrementAndGet() == 1) {
                throw new OutOfMemoryError("unable to create native thread");
            }
            return Thread.ofVirtual().unstarted(r);
        };
        BlockingEcho server = server(factory, () -> { });
        Socket refused = connect(server);
        assertThat(refused.getInputStream().read()).isEqualTo(-1);    // closed at once
        Socket next = connect(server);
        assertThat(roundTrip(next, 9)).isEqualTo(9);                  // the loop went on
    }

    @Test
    void closingTheListenerStopsAcceptingButKeepsOpenConnections() throws Exception {
        BlockingEcho server = server(Thread.ofVirtual().factory(), () -> { });
        Socket open = connect(server);
        roundTrip(open, 1);
        server.listener.close();
        assertThat(roundTrip(open, 2)).isEqualTo(2);
        int port = server.listener.getLocalPort();
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> new Socket(InetAddress.getLoopbackAddress(), port))
                .isInstanceOf(IOException.class);
    }
}
