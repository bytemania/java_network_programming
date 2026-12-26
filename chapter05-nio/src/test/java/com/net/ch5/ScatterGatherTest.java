package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScatterGatherTest {

    @Test
    void oneGatheringWriteAndOneScatteringReadMoveTheWholeFrame() throws Exception {
        List<String> lines = new ArrayList<>();
        ScatterGather.Demo d = ScatterGather.demo(lines::add);

        assertThat(d.gathered()).isEqualTo(9);
        assertThat(d.scattered()).isEqualTo(9);
        assertThat(d.header()).isEqualTo(5);
        assertThat(d.body()).isEqualTo("hello");
        assertThat(d.manyWritten()).isEqualTo(1024);        // IOV_MAX, not 3000
        assertThat(lines).containsExactly(
                "gathering write: 9 bytes",
                "scattering read: 9 bytes, header 5, body hello",
                "3000 one-byte buffers: one call wrote 1024");
    }

    @Test
    void aGatheringWriteThatStopsInsideTheBodyLeavesTheHeaderFull() throws Exception {
        int bodySize = 8 << 20;
        ScatterGather.Partial p = ScatterGather.partial(bodySize);

        assertThat(p.written()).isPositive().isLessThan(4 + bodySize);
        assertThat(p.headerPosition()).isEqualTo(4);          // skipped by the next call
        assertThat(p.bodyPosition()).isEqualTo(p.written() - 4);
        assertThat(p.bodyRemaining()).isEqualTo(bodySize - p.bodyPosition());
    }

    @Test
    void aScatteringReadMayStopInTheMiddleOfTheHeader() throws Exception {
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
                SocketChannel out = SocketChannel.open(listener.getLocalAddress());
                SocketChannel in = listener.accept()) {
            out.write(ByteBuffer.wrap(new byte[] {0, 0}));    // half a header
            ByteBuffer header = ByteBuffer.allocate(4);
            ByteBuffer body = ByteBuffer.allocate(8);
            long n = in.read(new ByteBuffer[] {header, body});

            assertThat(n).isEqualTo(2);
            assertThat(header.position()).isEqualTo(2);
            assertThat(body.position()).isZero();             // never reached
        }
    }

    @Test
    void theBoundaryBetweenBuffersIsNotOnTheWire() throws Exception {
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
                SocketChannel out = SocketChannel.open(listener.getLocalAddress());
                SocketChannel in = listener.accept()) {
            out.write(new ByteBuffer[] {ByteBuffer.wrap(new byte[] {0, 0, 0, 5}),
                    ByteBuffer.wrap("hello".getBytes())});
            ByteBuffer odd = ByteBuffer.allocate(6);          // splits at 6, not at 4
            ByteBuffer rest = ByteBuffer.allocate(3);
            in.read(new ByteBuffer[] {odd, rest});
            assertThat(odd.position() + rest.position()).isEqualTo(9);
            assertThat(odd.position()).isEqualTo(6);
            assertThat(new String(rest.array(), 0, rest.position())).isEqualTo("llo");
        }
    }

    @Test
    void allThreeWaysDeliverEveryByte() throws Exception {
        List<String> lines = new ArrayList<>();
        List<ScatterGather.Timing> timings = ScatterGather.timings(5_000, lines::add);

        assertThat(timings).hasSize(3);
        assertThat(timings).extracting(ScatterGather.Timing::name)
                .containsExactly("two writes", "copy, one write", "gathering write");
        assertThat(timings).allSatisfy(t -> {
            assertThat(t.received()).isEqualTo(5_000L * (4 + ScatterGather.BODY));
            assertThat(t.millis()).isNotNegative();
        });
        assertThat(lines).hasSize(3);
    }
}
