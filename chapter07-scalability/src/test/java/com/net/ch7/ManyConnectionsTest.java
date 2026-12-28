package com.net.ch7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class ManyConnectionsTest {

    @Test
    void connectKeepsAConnectionThatWasAnswered() throws Exception {
        BlockingEcho server = new BlockingEcho(Thread.ofVirtual().factory(), () -> { });
        List<Socket> open = new ArrayList<>();
        try {
            assertThat(ManyConnections.connect(server.listener.getLocalPort(), open)).isTrue();
            assertThat(open).hasSize(1);
            assertThat(open.getFirst().getSoLinger()).isZero();
        } finally {
            for (Socket s : open) {
                s.close();
            }
            server.listener.close();
        }
    }

    @Test
    void connectSaysNoWhenNothingListens() throws IOException {
        int port;
        try (ServerSocket free = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = free.getLocalPort();
        }
        List<Socket> open = new ArrayList<>();
        assertThat(ManyConnections.connect(port, open)).isFalse();
        assertThat(open).isEmpty();
    }

    @Test
    void reportSendsALineAndReadsMemoryAndThreads() throws IOException {
        StringWriter sent = new StringWriter();
        long[] numbers = ManyConnections.report(
                new BufferedReader(new StringReader("51904 9\n")), new PrintWriter(sent, true));
        assertThat(numbers).containsExactly(51_904, 9);
        assertThat(sent.toString()).isEqualTo(System.lineSeparator());
    }

    @Test
    void printsOneLineForEachDesign() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            ManyConnections.main(new String[] {"20"});
        } finally {
            System.setOut(console);
        }
        List<String> lines = bytes.toString().lines().toList();
        assertThat(lines).hasSize(4);
        assertThat(lines.get(1)).matches("platform +20 .*KiB");
        assertThat(lines.get(2)).matches("virtual +20 .*KiB");
        assertThat(lines.get(3)).matches("one loop +20 .*KiB");
    }
}
