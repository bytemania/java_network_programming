package com.net.ch3;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import jdk.net.ExtendedSocketOptions;

/** A server that answers heartbeats and closes connections that fall silent. */
public class HeartbeatServer {

    static final int TIMEOUT_MS = 3_000;    // a client must send something every 3 s
    static final long START = System.nanoTime();

    static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 5050;
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(port, 50, loopback)) {
            log("listening on " + listener.getLocalSocketAddress());
            while (true) {
                Socket s = listener.accept();
                Thread.ofVirtual().start(() -> serve(s, TIMEOUT_MS));
            }
        }
    }

    /** Serves one client; it must send something at least every timeoutMs. */
    static void serve(Socket s, int timeoutMs) {
        String peer = "client " + s.getPort();
        int pings = 0;
        try (s) {
            configureKeepAlive(s);
            s.setTcpNoDelay(true);
            s.setSoTimeout(timeoutMs);           // the heartbeat deadline
            log(peer + " connected");
            BufferedReader in = new BufferedReader(new InputStreamReader(
                    s.getInputStream(), StandardCharsets.US_ASCII));
            OutputStream out = s.getOutputStream();
            String line;
            while ((line = in.readLine()) != null) {
                String reply = switch (line) {
                    case "PING" -> "PONG";
                    case "BYE" -> "BYE";
                    default -> "ECHO " + line;
                };
                out.write((reply + "\n").getBytes(StandardCharsets.US_ASCII));
                if (line.equals("PING")) {
                    pings++;
                } else {
                    log(peer + " sent " + line + ", answered " + pings + " PING(s)");
                }
                if (line.equals("BYE")) {
                    return;                      // closes the socket
                }
            }
            log(peer + " closed the connection");
        } catch (SocketTimeoutException e) {
            log(peer + " sent nothing for " + timeoutMs
                    + " ms: declared dead, closing");
        } catch (IOException e) {
            log(peer + " failed: " + e);
        }
    }

    /** Kernel probes after 30 s of silence, every 5 s, at most 4 unanswered. */
    static void configureKeepAlive(Socket s) throws IOException {
        s.setKeepAlive(true);
        if (s.supportedOptions().contains(ExtendedSocketOptions.TCP_KEEPIDLE)) {
            s.setOption(ExtendedSocketOptions.TCP_KEEPIDLE, 30);
            s.setOption(ExtendedSocketOptions.TCP_KEEPINTERVAL, 5);
            s.setOption(ExtendedSocketOptions.TCP_KEEPCOUNT, 4);
        }
    }

    static void log(String message) {
        double seconds = (System.nanoTime() - START) / 1e9;
        IO.println("%5.1f s  %s".formatted(seconds, message));
    }
}
