package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FileDescriptorsTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    @Test
    void theJvmReportsALimitAndAPositiveOpenCount() {
        assertThat(FileDescriptors.OS.getMaxFileDescriptorCount()).isGreaterThan(0);
        assertThat(FileDescriptors.open()).isPositive();
        assertThat(FileDescriptors.count()).endsWith(" open");
    }

    @Test
    void eachConnectionInOneProcessCostsTwoDescriptorsAndCloseGivesThemBack()
            throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, LOOPBACK)) {
            InetSocketAddress at = new InetSocketAddress(LOOPBACK, listener.getLocalPort());
            long before = FileDescriptors.open();
            List<String> log = new ArrayList<>();

            List<Socket> leaked = FileDescriptors.leak(listener, at, 20, log::add);
            long during = FileDescriptors.open();
            for (Socket s : leaked) {
                s.close();
            }
            long after = FileDescriptors.open();

            assertThat(leaked).hasSize(40);
            assertThat(during - before).isBetween(40L, 44L);   // tolerates JVM housekeeping
            assertThat(after).isLessThanOrEqualTo(before + 2);
            assertThat(log).containsExactly("stopped at the maximum of 20 connections");
        }
    }

    @Test
    void leakLogsTheCountEveryHundredSockets() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 200, LOOPBACK)) {
            InetSocketAddress at = new InetSocketAddress(LOOPBACK, listener.getLocalPort());
            List<String> log = new ArrayList<>();

            List<Socket> leaked = FileDescriptors.leak(listener, at, 50, log::add);
            for (Socket s : leaked) {
                s.close();
            }

            assertThat(log).hasSize(2);
            assertThat(log.get(0)).startsWith("after  50 connections").endsWith(" open");
        }
    }
}
