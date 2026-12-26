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

class NonBlockingIoTest {

    @Test
    void everyOperationReportsWhatItCouldDo() throws Exception {
        List<String> lines = new ArrayList<>();
        NonBlockingIo.Findings f = NonBlockingIo.run(lines::add);

        assertThat(f.acceptEmpty()).isNull();
        assertThat(f.acceptedBlocking()).isTrue();
        assertThat(f.registerWhileBlocking()).contains("IllegalBlockingModeException");
        assertThat(f.readNothing()).isZero();
        assertThat(f.readBytes()).isEqualTo(5);
        assertThat(f.readFullBuffer()).isZero();
        assertThat(f.firstWrite()).isPositive().isLessThan(4 << 20);
        assertThat(f.secondWrite()).isZero();
        assertThat(f.peerClosed()).startsWith("read, peer");
        assertThat(f.endOfStream()).isEqualTo(-1);
        assertThat(lines).hasSizeGreaterThanOrEqualTo(11);
    }

    @Test
    void interruptClosesTheChannelButNotThePeer() throws Exception {
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0))) {
            listener.configureBlocking(false);
            NonBlockingIo.Interrupted r = NonBlockingIo.interruptCloses(listener, _ -> { });
            assertThat(r.exception()).contains("ClosedByInterruptException");
            assertThat(r.serverOpen()).isFalse();
            assertThat(r.clientOpen()).isTrue();
        }
    }

    @Test
    void writeUntilZeroStopsWhenTheSendBufferIsFull() throws Exception {
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
                SocketChannel client = SocketChannel.open(listener.getLocalAddress());
                SocketChannel server = NonBlockingIo.acceptNow(listener)) {
            assertThat(client.isOpen()).isTrue();
            server.configureBlocking(false);
            ByteBuffer out = ByteBuffer.allocateDirect(4 << 20);
            assertThat(NonBlockingIo.writeUntilZero(server, out)).isZero();
            assertThat(out.hasRemaining()).isTrue();
        }
    }
}
