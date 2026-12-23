package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.StandardSocketOptions;
import org.junit.jupiter.api.Test;

class ReuseAddressTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    @Test
    void theServersSideClosingFirstLeavesATimeWaitOnItsPort() throws Exception {
        InetSocketAddress at = ReuseAddress.leaveTimeWait(LOOPBACK);

        assertThat(TcpStates.states(at.getPort()))
                .anyMatch(l -> l.endsWith("TIME_WAIT") || l.startsWith("TIME-WAIT"));
    }

    @Test
    void bindFailsWithoutReuseAddressAndSucceedsWithIt() throws Exception {
        InetSocketAddress at = ReuseAddress.leaveTimeWait(LOOPBACK);

        assertThat(ReuseAddress.bind(at, false))
                .isEqualTo("SO_REUSEADDR=false: java.net.BindException: Address already in use");
        assertThat(ReuseAddress.bind(at, true))
                .isEqualTo("SO_REUSEADDR=true: bound to port " + at.getPort());
    }

    @Test
    void reuseAddressDoesNotAllowTwoListenersOnOnePort() throws Exception {
        try (ServerSocket a = new ServerSocket()) {
            a.setReuseAddress(true);
            a.bind(new InetSocketAddress(LOOPBACK, 0), 50);

            assertThat(ReuseAddress.bind(new InetSocketAddress(LOOPBACK, a.getLocalPort()), true))
                    .contains("Address already in use");
        }
    }

    @Test
    void reusePortAllowsTwoListenersOnOnePort() throws Exception {
        try (ServerSocket probe = new ServerSocket()) {
            assumeTrue(probe.supportedOptions().contains(StandardSocketOptions.SO_REUSEPORT),
                    "SO_REUSEPORT is not supported here");
        }

        String result = ReuseAddress.reusePort(LOOPBACK);

        assertThat(result).startsWith("SO_REUSEPORT=true: two listeners, ports ");
        String[] ports = result.substring(result.lastIndexOf("ports ") + 6).split(" and ");
        assertThat(ports[0]).isEqualTo(ports[1]);
    }
}
