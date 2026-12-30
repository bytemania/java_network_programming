package com.net.ch11;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;

/** Loses the request, and then the answer. What does the client see? */
public class UnknownResult {

    static void main() throws IOException {
        for (LossyLink.Loss loss : LossyLink.Loss.values()) {
            try (CashDesk desk = new CashDesk(0);
                    LossyLink link = new LossyLink(desk.port(), () -> loss)) {
                String result;
                try {
                    result = "receipt " + pay(link.port(), 1, 320, 1_000);
                } catch (IOException e) {
                    result = e.toString();
                }
                IO.println("lost: %-8s client: %-22s  desk took %d cents".formatted(
                        loss, result, desk.charged()));
            }
        }
    }

    /** One try: one connection, one request, one answer. */
    static long pay(int port, long number, int cents, int millis) throws IOException {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port),
                    millis);
            s.setSoTimeout(millis);
            s.getOutputStream().write(
                    ByteBuffer.allocate(12).putLong(number).putInt(cents).array());
            return new DataInputStream(s.getInputStream()).readLong();
        }
    }
}
