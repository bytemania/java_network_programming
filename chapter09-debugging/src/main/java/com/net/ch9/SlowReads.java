package com.net.ch9;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordingStream;

/** The JVM reports every read that takes longer than 20 ms. */
public class SlowReads {

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 5, loopback);
             RecordingStream jfr = new RecordingStream()) {
            int port = listener.getLocalPort();
            jfr.enable("jdk.SocketRead").withThreshold(Duration.ofMillis(20))
                    .withStackTrace();
            jfr.onEvent("jdk.SocketRead", e -> {
                if (e.getInt("port") == port) {          // only the client's reads
                    IO.println("%4d ms for %d byte, at %s".formatted(
                            e.getDuration().toMillis(), e.getLong("bytesRead"),
                            where(e)));
                }
            });
            jfr.startAsync();

            Thread.ofVirtual().start(() -> serve(listener));
            try (Socket s = new Socket(loopback, port)) {
                for (int i = 1; i <= 100; i++) {
                    s.getOutputStream().write(i);
                    s.getInputStream().read();
                }
            }
            jfr.stop();                          // waits for the last events
            IO.println("100 requests are done");
        }
    }

    /** The first line of our own code in the stack trace. */
    static String where(RecordedEvent e) {
        for (RecordedFrame f : e.getStackTrace().getFrames()) {
            if (f.getMethod().getType().getName().startsWith("com.net")) {
                return f.getMethod().getName() + ", line " + f.getLineNumber();
            }
        }
        return "unknown";
    }

    /** Every 25th answer is slow. */
    static void serve(ServerSocket listener) {
        try (Socket s = listener.accept()) {
            for (int i; (i = s.getInputStream().read()) >= 0; ) {
                Thread.sleep(i % 25 == 0 ? i * 2 : 0);
                s.getOutputStream().write(i);
            }
        } catch (IOException | InterruptedException e) {
            // the client has gone
        }
    }
}
