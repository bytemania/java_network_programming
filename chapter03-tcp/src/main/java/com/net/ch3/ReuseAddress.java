package com.net.ch3;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.StandardSocketOptions;

/** Restarting a server while its old connection is in TIME_WAIT. */
public class ReuseAddress {

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        InetSocketAddress at = leaveTimeWait(loopback);
        Thread.sleep(100);
        for (String line : TcpStates.states(at.getPort())) {
            IO.println(line);
        }

        for (boolean reuse : new boolean[] {false, true}) {
            IO.println(bind(at, reuse));
        }

        // SO_REUSEPORT: two listening sockets on the same address and port
        IO.println(reusePort(loopback));
    }

    /**
     * Opens and closes a connection so that the server's side closes first. The
     * server's port is then held by a TIME_WAIT entry, and its address is returned.
     */
    static InetSocketAddress leaveTimeWait(InetAddress loopback) throws Exception {
        try (ServerSocket first = new ServerSocket(0, 50, loopback)) {
            InetSocketAddress at = new InetSocketAddress(loopback, first.getLocalPort());
            Socket client = new Socket();
            client.connect(at, 2_000);
            Socket server = first.accept();
            server.close();                       // the server closes first ...
            Thread.sleep(100);
            client.close();                       // ... so it holds the TIME_WAIT
            return at;
        } finally {
            Thread.sleep(100);
        }
    }

    /** Binds the address with SO_REUSEADDR on or off, and says what happened. */
    static String bind(InetSocketAddress at, boolean reuse) {
        try (ServerSocket again = new ServerSocket()) {
            again.setReuseAddress(reuse);         // must be set before bind
            again.bind(at, 50);
            return "SO_REUSEADDR=" + reuse + ": bound to port " + at.getPort();
        } catch (IOException e) {
            return "SO_REUSEADDR=" + reuse + ": " + e;
        }
    }

    /** Binds two listening sockets to one port with SO_REUSEPORT. */
    static String reusePort(InetAddress loopback) throws IOException {
        try (ServerSocket a = new ServerSocket();
                ServerSocket b = new ServerSocket()) {
            a.setOption(StandardSocketOptions.SO_REUSEPORT, true);
            b.setOption(StandardSocketOptions.SO_REUSEPORT, true);
            a.bind(new InetSocketAddress(loopback, 0), 50);
            b.bind(new InetSocketAddress(loopback, a.getLocalPort()), 50);
            return "SO_REUSEPORT=true: two listeners, ports " + a.getLocalPort()
                    + " and " + b.getLocalPort();
        }
    }
}
