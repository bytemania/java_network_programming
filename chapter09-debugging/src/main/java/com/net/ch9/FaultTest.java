package com.net.ch9;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** A client that waits at most one second. Does it, with every fault? */
public class FaultTest {

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback)) {
            Thread.ofVirtual().start(() -> serve(listener));
            for (FaultProxy.Fault fault : FaultProxy.Fault.values()) {
                try (FaultProxy proxy =
                             new FaultProxy(listener.getLocalPort(), fault)) {
                    long start = System.nanoTime();
                    String result = ask(proxy.port());
                    IO.println("%-7s %5d ms  %s".formatted(fault,
                            (System.nanoTime() - start) / 1_000_000, result));
                }
            }
        }
    }

    /** Sends one question and waits for the 20 bytes of the answer. */
    static String ask(int port) {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            s.setSoTimeout(1_000);               // the only protection
            s.getOutputStream().write('?');
            byte[] answer = new byte[20];
            new DataInputStream(s.getInputStream()).readFully(answer);
            return "20 bytes";
        } catch (IOException e) {
            return e.toString();
        }
    }

    static void serve(ServerSocket listener) {
        try {
            while (true) {
                Socket s = listener.accept();
                Thread.ofVirtual().start(() -> answer(s));
            }
        } catch (IOException e) {
            // the test is over
        }
    }

    static void answer(Socket s) {
        try (s) {
            s.getInputStream().read();
            s.getOutputStream().write(new byte[20]);
            s.getInputStream().read();           // wait until the client has gone
        } catch (IOException e) {
            // the client has gone
        }
    }
}
