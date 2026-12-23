package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import org.junit.jupiter.api.Test;

class SocketLifecycleTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    @Test
    void newSocketIsNeitherBoundNorConnected() throws Exception {
        try (Socket s = new Socket()) {
            assertThat(s.isBound()).isFalse();
            assertThat(s.isConnected()).isFalse();
            assertThat(s.isClosed()).isFalse();
            assertThat(s.getLocalPort()).isEqualTo(-1);
        }
    }

    @Test
    void connectedStaysTrueAfterCloseAndOperationsThrow() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            Socket s = new Socket();
            s.connect(new InetSocketAddress(LOOPBACK, listener.getLocalPort()), 2_000);
            try (Socket peer = listener.accept()) {
                assertThat(peer.isConnected()).isTrue();
                assertThat(s.isConnected()).isTrue();
                s.shutdownOutput();
                assertThat(s.isOutputShutdown()).isTrue();
                assertThat(s.isInputShutdown()).isFalse();
                s.close();
                assertThat(s.isClosed()).isTrue();
                assertThat(s.isConnected()).isTrue();          // history, not present
                assertThatThrownBy(s::getInputStream)
                        .isInstanceOf(SocketException.class)
                        .hasMessage("Socket is closed");
            }
        }
    }

    @Test
    void closingTheInputStreamClosesTheWholeSocket() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK);
                Socket t = new Socket()) {
            t.connect(new InetSocketAddress(LOOPBACK, listener.getLocalPort()), 2_000);
            try (Socket peer = listener.accept()) {
                assertThat(peer.isConnected()).isTrue();
                t.getInputStream().close();
                assertThat(t.isClosed()).isTrue();
            }
        }
    }

    @Test
    void serverSocketIsBoundOnlyAfterBind() throws Exception {
        try (ServerSocket listener = new ServerSocket()) {
            assertThat(SocketLifecycle.row("server created", listener))
                    .startsWith("server created       false").endsWith("-1");
            listener.bind(new InetSocketAddress(LOOPBACK, 0), 50);
            assertThat(listener.isBound()).isTrue();
            assertThat(SocketLifecycle.row("server bound", listener))
                    .startsWith("server bound         true")
                    .endsWith(String.valueOf(listener.getLocalPort()));
        }
    }

    @Test
    void rowAlignsTheColumnsLikeTheBook() throws Exception {
        try (Socket s = new Socket()) {
            assertThat(SocketLifecycle.row("created", s))
                    .isEqualTo("created              false  false      false   false    false     -1");
        }
    }
}
