package com.net.ch3;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketOption;
import java.net.StandardSocketOptions;
import java.util.Comparator;

/** Prints every option a connected socket supports, with its default value. */
public class SocketDefaults {

    static void main() throws IOException {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback);
                Socket s = new Socket()) {
            int port = listener.getLocalPort();
            s.connect(new InetSocketAddress(loopback, port), 2_000);
            IO.println("Socket options (" + System.getProperty("os.name") + "):");
            s.supportedOptions().stream()
                    .sorted(Comparator.comparing(SocketOption::name))
                    .forEach(o -> IO.println("  %-24s %-16s %s".formatted(o.name(),
                            value(s, o), o.getClass().getPackageName())));
            IO.println("ServerSocket options:");
            listener.supportedOptions().stream()
                    .sorted(Comparator.comparing(SocketOption::name))
                    .forEach(o -> IO.println("  %-24s %s".formatted(o.name(),
                            value(listener, o))));

            // A buffer size is a request: the kernel decides what it grants
            for (int asked : new int[] {1, 4096, 1 << 20, 64 << 20}) {
                IO.println("SO_RCVBUF asked %-9d granted %d"
                        .formatted(asked, granted(s, asked)));
            }
        }
    }

    /** Asks for a receive buffer size and reads back what the kernel granted. */
    static int granted(Socket s, int asked) throws IOException {
        s.setOption(StandardSocketOptions.SO_RCVBUF, asked);
        return s.getOption(StandardSocketOptions.SO_RCVBUF);
    }

    static Object value(Socket s, SocketOption<?> o) {
        try {
            return s.getOption(o);
        } catch (IOException | UnsupportedOperationException e) {
            return "(" + e.getClass().getSimpleName() + ")";
        }
    }

    static Object value(ServerSocket s, SocketOption<?> o) {
        try {
            return s.getOption(o);
        } catch (IOException | UnsupportedOperationException e) {
            return "(" + e.getClass().getSimpleName() + ")";
        }
    }
}
