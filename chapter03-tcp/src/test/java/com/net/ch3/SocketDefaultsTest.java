package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketOption;
import java.net.StandardSocketOptions;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class SocketDefaultsTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    @Test
    void connectedSocketHasTheDocumentedDefaults() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
                Socket s = new Socket()) {
            s.connect(new InetSocketAddress(LOOPBACK, listener.getLocalPort()), 2_000);

            assertThat(SocketDefaults.value(s, StandardSocketOptions.TCP_NODELAY)).isEqualTo(false);
            assertThat(SocketDefaults.value(s, StandardSocketOptions.SO_KEEPALIVE)).isEqualTo(false);
            assertThat(SocketDefaults.value(s, StandardSocketOptions.SO_LINGER)).isEqualTo(-1);
            assertThat(SocketDefaults.value(s, StandardSocketOptions.IP_TOS)).isEqualTo(0);
            assertThat((Integer) SocketDefaults.value(s, StandardSocketOptions.SO_RCVBUF))
                    .isPositive();
            assertThat(names(s.supportedOptions())).contains("SO_RCVBUF", "SO_SNDBUF",
                    "SO_KEEPALIVE", "SO_LINGER", "TCP_NODELAY", "IP_TOS");
        }
    }

    @Test
    void serverSocketReusesTheAddressAndRejectsSocketOnlyOptions() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            assertThat(names(listener.supportedOptions()))
                    .contains("SO_RCVBUF", "SO_REUSEADDR")
                    .doesNotContain("TCP_NODELAY");
            assertThat(SocketDefaults.value(listener, StandardSocketOptions.TCP_NODELAY))
                    .isEqualTo("(UnsupportedOperationException)");
        }
    }

    @Test
    void valueReportsAClosedSocketAsAnException() throws Exception {
        Socket s = new Socket();
        s.close();
        assertThat(SocketDefaults.value(s, StandardSocketOptions.TCP_NODELAY).toString())
                .startsWith("(");
    }

    @Test
    void aBufferSizeIsARequestTheKernelMayChange() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
                Socket s = new Socket()) {
            s.connect(new InetSocketAddress(LOOPBACK, listener.getLocalPort()), 2_000);

            assertThat(SocketDefaults.granted(s, 1)).isPositive();          // raised to a minimum
            assertThat(SocketDefaults.granted(s, 4096)).isGreaterThanOrEqualTo(4096);
            assertThat(SocketDefaults.granted(s, 64 << 20)).isLessThan(64 << 20);  // capped
        }
    }

    private static Set<String> names(Set<SocketOption<?>> options) {
        return options.stream().map(SocketOption::name).collect(Collectors.toSet());
    }
}
