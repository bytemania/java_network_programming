package com.net.ch8;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Arrays;

/** A polite client asks 100 times while a greedy one sends without a pause. */
final class TurnLoopTest {

    static void main() throws Exception {
        ask("read once per turn", new TurnLoop(false));
        ask("read until empty", new TurnLoop(true));
    }

    static void ask(String name, TurnLoop server) throws Exception {
        InetSocketAddress address =
                (InetSocketAddress) server.listener.getLocalAddress();
        try (Socket polite = connect(address); Socket greedy = connect(address)) {
            Thread.ofPlatform().daemon().start(() -> flood(greedy));
            Thread.sleep(200);
            polite.setSoTimeout(3_000);
            double[] ms = new double[100];
            for (int i = 0; i < ms.length; i++) {
                long start = System.nanoTime();
                polite.getOutputStream().write('?');
                polite.getInputStream().read();
                ms[i] = (System.nanoTime() - start) / 1e6;
                Thread.sleep(5);
            }
            Arrays.sort(ms);
            IO.println("%-20s median %.2f ms, slowest %.2f ms".formatted(
                    name, ms[50], ms[99]));
        } catch (SocketTimeoutException e) {
            IO.println("%-20s no answer within 3 seconds".formatted(name));
        }
    }

    static Socket connect(InetSocketAddress address) throws IOException {
        Socket s = new Socket(address.getAddress(), address.getPort());
        s.setTcpNoDelay(true);
        return s;
    }

    static void flood(Socket greedy) {
        try {
            while (true) {
                greedy.getOutputStream().write(new byte[256 * 1024]);
            }
        } catch (IOException e) {
            // the measurement is over
        }
    }
}
