package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ProtocolException;
import java.net.Socket;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FrameConnectionTest {

    /** Writes down what a connection reports. */
    private static final class Events implements FrameConnection.Listener {
        final List<Frame> frames = Collections.synchronizedList(new ArrayList<>());
        final List<String> threads = Collections.synchronizedList(new ArrayList<>());
        final List<Exception> closed = Collections.synchronizedList(new ArrayList<>());
        volatile int closes;
        volatile boolean countAsBusy;

        @Override
        public void frame(FrameConnection c, Frame f) {
            threads.add(Thread.currentThread().getName());
            frames.add(f);
            if (countAsBusy) {
                c.busy++;
            }
        }

        @Override
        public void closed(FrameConnection c, Exception why) {
            closes++;
            if (why != null) {
                closed.add(why);
            }
        }
    }

    private EventLoop loop;
    private ServerSocketChannel listener;
    private final List<Socket> peers = new ArrayList<>();

    @BeforeEach
    void start() throws IOException {
        loop = new EventLoop("fc-loop", _ -> { });
        listener = ServerSocketChannel.open();
        listener.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
    }

    @AfterEach
    void stop() throws IOException {
        for (Socket s : peers) {
            s.close();
        }
        listener.close();
        loop.stop();
    }

    private <T> T inLoop(Callable<T> task) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        loop.execute(() -> {
            try {
                result.complete(task.call());
            } catch (Exception e) {
                result.completeExceptionally(e);
            }
        });
        return result.get(5, TimeUnit.SECONDS);
    }

    /** A connection of the server side, and the blocking socket of its peer. */
    private record Pair(FrameConnection connection, Socket peer, Events events) { }

    private Pair pair() throws Exception {
        Events events = new Events();
        Socket peer = new Socket(InetAddress.getLoopbackAddress(),
                ((InetSocketAddress) listener.getLocalAddress()).getPort());
        peer.setSoTimeout(5_000);
        peers.add(peer);
        SocketChannel accepted = listener.accept();
        FrameConnection c = inLoop(() -> new FrameConnection(loop, accepted, events));
        return new Pair(c, peer, events);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long end = System.nanoTime() + 5_000_000_000L;
        while (!condition.getAsBoolean() && System.nanoTime() < end) {
            Thread.sleep(5);
        }
        assertThat(condition.getAsBoolean()).as("condition within 5 s").isTrue();
    }

    private static void write(Socket s, Frame... frames) throws IOException {
        for (Frame f : frames) {
            s.getOutputStream().write(f.encode().array());
        }
        s.getOutputStream().flush();
    }

    @Test
    void framesReachTheListenerInTheLoopInTheirOrder() throws Exception {
        Pair p = pair();
        write(p.peer, new Frame(1, Frame.PING, new byte[0]),
                new Frame(2, Frame.ECHO, new byte[] {7}), new Frame(3, Frame.PING, new byte[0]));
        await(() -> p.events.frames.size() == 3);
        assertThat(p.events.frames).extracting(Frame::id).containsExactly(1, 2, 3);
        assertThat(p.events.threads).containsOnly("fc-loop");
    }

    @Test
    void aFrameThatArrivesInPiecesIsPutTogether() throws Exception {
        Pair p = pair();
        byte[] bytes = new Frame(9, Frame.ECHO, new byte[] {1, 2, 3, 4}).encode().array();
        for (byte b : bytes) {
            p.peer.getOutputStream().write(b);
            p.peer.getOutputStream().flush();
            Thread.sleep(5);
        }
        await(() -> p.events.frames.size() == 1);
        assertThat(p.events.frames.getFirst().payload()).containsExactly(1, 2, 3, 4);
    }

    @Test
    void aBufferIsHeldOnlyWhileAFrameIsHalfRead() throws Exception {
        Pair p = pair();
        write(p.peer, new Frame(1, Frame.PING, new byte[0]));
        await(() -> p.events.frames.size() == 1);
        assertThat(loop.buffers.lent()).isZero();         // a whole frame: given back at once

        byte[] bytes = new Frame(2, Frame.ECHO, new byte[10]).encode().array();
        p.peer.getOutputStream().write(bytes, 0, 6);      // 6 of 19 bytes
        p.peer.getOutputStream().flush();
        await(() -> loop.buffers.lent() == 1);
        p.peer.getOutputStream().write(bytes, 6, bytes.length - 6);
        p.peer.getOutputStream().flush();
        await(() -> p.events.frames.size() == 2);
        await(() -> loop.buffers.lent() == 0);
        assertThat(loop.buffers.total()).isEqualTo(1);    // one buffer served both
    }

    @Test
    void sendWritesFramesToThePeerInOrder() throws Exception {
        Pair p = pair();
        inLoop(() -> {
            p.connection.send(new Frame(1, Frame.OK, new byte[] {5}));
            p.connection.send(new Frame(2, Frame.BUSY, new byte[0]));
            return null;
        });
        Frame first = Frame.read(p.peer.getInputStream());
        Frame second = Frame.read(p.peer.getInputStream());
        assertThat(first.id()).isEqualTo(1);
        assertThat(first.payload()).containsExactly(5);
        assertThat(second.type()).isEqualTo(Frame.BUSY);
    }

    @Test
    void aBrokenFrameClosesTheConnectionAndGivesBackTheBuffer() throws Exception {
        Pair p = pair();
        p.peer.getOutputStream().write(new byte[] {0x7f, 0, 0, 0, 1, 2, 3});   // length 2 GiB
        p.peer.getOutputStream().flush();
        await(() -> p.events.closes == 1);
        assertThat(p.events.closed).singleElement().isInstanceOf(ProtocolException.class);
        assertThat(loop.buffers.lent()).isZero();
        assertThat(p.connection.closed).isTrue();
    }

    @Test
    void after64RequestsWithoutAnswerTheConnectionStopsDecodingUntilItIsAllowedAgain()
            throws Exception {
        Pair p = pair();
        p.events.countAsBusy = true;
        Frame[] many = new Frame[70];
        for (int i = 0; i < many.length; i++) {
            many[i] = new Frame(i + 1, Frame.PING, new byte[0]);
        }
        write(p.peer, many);
        await(() -> p.events.frames.size() == FrameConnection.MAX_BUSY);
        Thread.sleep(200);
        // 6 are kept back: in the buffer, or in the socket if they came in a second read
        assertThat(p.events.frames).hasSize(FrameConnection.MAX_BUSY);
        assertThat(loop.buffers.lent()).isLessThanOrEqualTo(1);

        inLoop(() -> {
            p.events.countAsBusy = false;
            p.connection.busy = 0;                    // the answers are there
            p.connection.update();
            return null;
        });
        await(() -> p.events.frames.size() == 70);
        assertThat(p.events.frames).extracting(Frame::id)
                .isEqualTo(java.util.stream.IntStream.rangeClosed(1, 70).boxed().toList());
        await(() -> loop.buffers.lent() == 0);
    }

    @Test
    void tooMuchQueuedOutputStopsReadingUntilThePeerReads() throws Exception {
        Pair p = pair();
        byte[] big = new byte[Frame.MAX_PAYLOAD];
        inLoop(() -> {
            for (int i = 0; i < 300; i++) {           // about 4.8 MB: more than the sockets hold
                p.connection.send(new Frame(i, Frame.OK, big));
            }
            return null;
        });
        write(p.peer, new Frame(1, Frame.PING, new byte[0]));
        Thread.sleep(300);
        assertThat(p.events.frames).isEmpty();        // not read: the answers are not gone

        for (int i = 0; i < 300; i++) {               // the peer takes its answers
            assertThat(Frame.read(p.peer.getInputStream()).id()).isEqualTo(i);
        }
        await(() -> p.events.frames.size() == 1);
    }

    @Test
    void finishFlushesTheOutputThenCloses() throws Exception {
        Pair p = pair();
        inLoop(() -> {
            p.connection.send(new Frame(1, Frame.OK, new byte[0]));
            p.connection.finish();
            return null;
        });
        assertThat(Frame.read(p.peer.getInputStream()).id()).isEqualTo(1);
        assertThat(Frame.read(p.peer.getInputStream())).isNull();         // then the end
        await(() -> p.events.closes == 1);
        assertThat(p.events.closed).isEmpty();                            // not an error
    }

    @Test
    void theEndOfTheStreamWaitsForRequestsThatAreStillWorkedOn() throws Exception {
        Pair p = pair();
        inLoop(() -> {
            p.connection.busy = 1;
            return null;
        });
        p.peer.shutdownOutput();                      // no more requests
        Thread.sleep(200);
        assertThat(p.events.closes).isZero();         // an answer is still due
        inLoop(() -> {
            p.connection.send(new Frame(1, Frame.OK, new byte[0]));
            p.connection.busy = 0;
            p.connection.update();
            return null;
        });
        assertThat(Frame.read(p.peer.getInputStream()).id()).isEqualTo(1);
        await(() -> p.events.closes == 1);
    }

    @Test
    void closeIsReportedOnceAndLaterSendsAreIgnored() throws Exception {
        Pair p = pair();
        inLoop(() -> {
            p.connection.close(null);
            p.connection.close(new IOException("again"));
            p.connection.send(new Frame(1, Frame.OK, new byte[0]));
            return null;
        });
        assertThat(p.events.closes).isEqualTo(1);
        assertThat(p.events.closed).isEmpty();
        assertThat(p.peer.getInputStream().read()).isEqualTo(-1);
    }

    @Test
    void aClientConnectionConnectsInTheLoopAndSendsWhatWasQueued() throws Exception {
        Events events = new Events();
        SocketChannel channel = SocketChannel.open();
        FrameConnection c = inLoop(() -> new FrameConnection(loop, channel, events));
        channel.connect(listener.getLocalAddress());          // not blocking: only starts
        inLoop(() -> {
            c.send(new Frame(1, Frame.PING, new byte[0]));    // queued before the connection
            return null;
        });
        try (SocketChannel accepted = listener.accept()) {
            Socket s = accepted.socket();
            s.setSoTimeout(5_000);
            assertThat(Frame.read(s.getInputStream()).id()).isEqualTo(1);
            accepted.write(new Frame(2, Frame.OK, new byte[0]).encode());
            await(() -> events.frames.size() == 1);
            assertThat(events.frames.getFirst().id()).isEqualTo(2);
        }
    }

    @Test
    void aFailedConnectionIsReportedAsClosedWithTheReason() throws Exception {
        int port = ((InetSocketAddress) listener.getLocalAddress()).getPort();
        listener.close();                                      // nobody listens there now
        Events events = new Events();
        SocketChannel channel = SocketChannel.open();
        inLoop(() -> new FrameConnection(loop, channel, events));
        channel.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port));
        await(() -> events.closes == 1);
        assertThat(events.closed).singleElement().isInstanceOf(IOException.class);
    }

    @Test
    void theBufferIsGivenBackWhenAConnectionClosesInTheMiddleOfAFrame() throws Exception {
        Pair p = pair();
        p.peer.getOutputStream().write(new byte[] {0, 0, 0, 20, 1});
        p.peer.getOutputStream().flush();
        await(() -> loop.buffers.lent() == 1);
        p.peer.close();
        await(() -> p.events.closes == 1);
        assertThat(loop.buffers.lent()).isZero();
    }
}
