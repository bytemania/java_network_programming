package com.net.ch12;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

/** Twenty connections send one byte from time to time, and take all the places. */
public class SlowAttack {

    static final int PLACES = 20;

    static void main() throws Exception {
        run("only a read timeout", 3_600_000);
        run("an alarm after 1 second", 1_000);
    }

    /** All places are taken by slow connections; then an honest customer tries for 4 seconds. */
    static void run(String title, int alarmMillis) throws Exception {
        try (GuardedServer server = new GuardedServer(PLACES, alarmMillis)) {
            int port = server.listener.getLocalPort();
            List<Socket> attackers = new ArrayList<>();
            for (int i = 0; i < PLACES; i++) {
                attackers.add(new Socket(InetAddress.getLoopbackAddress(), port));
            }
            Thread drip = Thread.ofVirtual().start(() -> drip(attackers));
            Thread.sleep(200);
            long start = System.nanoTime();
            String result = "never, in 4 seconds";
            for (int i = 0; i < 40; i++) {               // an honest customer
                if (ask(port)) {
                    long millis = (System.nanoTime() - start) / 1_000_000;
                    result = "after " + millis + " ms";
                    break;
                }
                Thread.sleep(100);
            }
            IO.println(title + ": the customer is served " + result);
            drip.interrupt();
            attackers.forEach(GuardedServer::close);
        }
    }

    /** Never fast enough to finish, and never slow enough for the read timeout. */
    static void drip(List<Socket> sockets) {
        try {
            for (int i = 0; i < GuardedServer.REQUEST - 1; i++) {
                for (Socket s : sockets) {
                    try {
                        s.getOutputStream().write('x');
                    } catch (IOException e) {
                        // thrown out by the server
                    }
                }
                Thread.sleep(600);
            }
        } catch (InterruptedException e) {
            // the test is over
        }
    }

    /** One honest request: true if the server answers it. */
    static boolean ask(int port) {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            s.setSoTimeout(1_000);
            s.getOutputStream().write(new byte[GuardedServer.REQUEST]);
            return s.getInputStream().read() == '!';
        } catch (IOException e) {
            return false;
        }
    }
}
