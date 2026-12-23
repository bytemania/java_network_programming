package com.net.ch3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Walks one connection through its states and asks the kernel for each of them. */
public class TcpStates {

    static void main(String[] args) throws Exception {
        int requested = args.length > 0 ? Integer.parseInt(args[0]) : 0;   // 0 = any free port
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(requested, 50, loopback)) {
            int port = listener.getLocalPort();
            show("1. server listening", port);

            Socket client = new Socket();
            client.connect(new InetSocketAddress(loopback, port), 2_000);
            Socket server = listener.accept();
            show("2. connected", port);

            OutputStream out = client.getOutputStream();
            out.write("request\n".getBytes(StandardCharsets.US_ASCII));
            client.shutdownOutput();                     // send FIN, keep reading
            InputStream in = server.getInputStream();
            byte[] request = in.readAllBytes();          // returns at the FIN
            Thread.sleep(100);
            show("3. client sent FIN, server read " + request.length
                    + " bytes and end of stream", port);

            byte[] answer = "reply\n".getBytes(StandardCharsets.US_ASCII);
            server.getOutputStream().write(answer);
            server.close();                              // the server's FIN
            byte[] reply = client.getInputStream().readAllBytes();
            client.close();
            Thread.sleep(100);
            show("4. server replied " + reply.length + " bytes and closed, client"
                    + " closed", port);

            long start = System.nanoTime();
            while (states(port).stream().anyMatch(l -> l.endsWith("TIME_WAIT"))) {
                Thread.sleep(250);
            }
            IO.println("5. TIME_WAIT gone after %.1f s"
                    .formatted((System.nanoTime() - start) / 1e9));
        }
    }

    static void show(String step, int port) throws IOException {
        IO.println(step);
        for (String line : states(port)) {
            IO.println("   " + line);
        }
    }

    /** The connections of a port, as netstat (macOS) or ss (Linux) prints them. */
    static List<String> states(int port) throws IOException {
        boolean mac = System.getProperty("os.name").startsWith("Mac");
        List<String> command = mac ? List.of("netstat", "-an", "-p", "tcp")
                : List.of("ss", "-tan");
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        try (var reader = p.inputReader()) {
            return filter(reader.lines().toList(), port, mac);
        }
    }

    /** Keeps the lines that mention the port and squeezes their white space. */
    static List<String> filter(List<String> lines, int port, boolean mac) {
        String suffix = (mac ? "." : ":") + port;
        return lines.stream()
                .filter(l -> l.matches(".*\\Q" + suffix + "\\E\\s.*"))
                .map(l -> l.trim().replaceAll("\\s+", " "))
                .toList();
    }
}
