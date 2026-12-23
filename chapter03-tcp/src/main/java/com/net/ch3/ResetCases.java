package com.net.ch3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Four ways to end a connection, and what the peer's read or write then sees. */
public class ResetCases {

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback)) {
            InetSocketAddress at = new InetSocketAddress(loopback,
                    listener.getLocalPort());
            IO.println(close(listener, at));
            IO.println(lingerZero(listener, at));
            IO.println(closeWithUnreadData(listener, at));
            IO.println(writeToClosedPeer(listener, at));
        }
    }

    /** 1. close(): FIN, the peer reads end of stream. */
    static String close(ServerSocket listener, InetSocketAddress at) throws Exception {
        try (Socket client = connect(at)) {
            Socket server = listener.accept();
            server.close();
            return report("1. close             ", client.getInputStream());
        }
    }

    /** 2. SO_LINGER 0, then close(): RST, the data in flight is lost. */
    static String lingerZero(ServerSocket listener, InetSocketAddress at) throws Exception {
        try (Socket client = connect(at)) {
            Socket server = listener.accept();
            server.getOutputStream().write(new byte[100]);
            server.setSoLinger(true, 0);
            server.close();
            Thread.sleep(100);
            return report("2. linger 0 + close  ", client.getInputStream());
        }
    }

    /** 3. close() with unread data in the receive buffer: RST (RFC 9293). */
    static String closeWithUnreadData(ServerSocket listener, InetSocketAddress at)
            throws Exception {
        try (Socket client = connect(at)) {
            Socket server = listener.accept();
            byte[] unread = "not read".getBytes(StandardCharsets.US_ASCII);
            client.getOutputStream().write(unread);
            Thread.sleep(100);
            server.close();
            Thread.sleep(100);
            return report("3. close, unread data", client.getInputStream());
        }
    }

    /** 4. Writing to a peer that has gone: the first write succeeds. */
    static String writeToClosedPeer(ServerSocket listener, InetSocketAddress at)
            throws Exception {
        StringBuilder result = new StringBuilder();
        try (Socket client = connect(at)) {
            Socket server = listener.accept();
            server.close();
            Thread.sleep(100);
            OutputStream out = client.getOutputStream();
            for (int i = 1; i <= 3; i++) {
                try {
                    out.write(new byte[10]);
                    result.append("4. write ").append(i).append(" to a closed peer: ok\n");
                    Thread.sleep(100);
                } catch (IOException e) {
                    result.append("4. write ").append(i).append(" to a closed peer: ")
                            .append(e.getClass().getSimpleName()).append(": ")
                            .append(e.getMessage()).append('\n');
                    break;
                }
            }
        }
        return result.toString().stripTrailing();
    }

    static Socket connect(InetSocketAddress at) throws IOException {
        Socket s = new Socket();
        s.connect(at, 2_000);
        s.setSoTimeout(2_000);
        return s;
    }

    /** Reads until end of stream or an exception, and says what each read gave. */
    static String report(String label, InputStream in) {
        StringBuilder seen = new StringBuilder(label + " -> read");
        try {
            int n;
            do {
                n = in.read(new byte[200]);
                seen.append(' ').append(n);
            } while (n > 0);
        } catch (IOException e) {
            seen.append(' ').append(e.getClass().getSimpleName()).append(": ")
                    .append(e.getMessage());
        }
        return seen.toString();
    }
}
