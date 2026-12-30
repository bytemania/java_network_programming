package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(20)
class BinaryShopTest {

    @Test
    void answersEachOrderWithItsNumberAndTotal() throws IOException {
        // the largest values: the total needs more than 32 bits
        Order largest = new Order(Order.U32, Order.U32, 0xffff, "tea");

        try (Socket client = connect()) {
            var in = new DataInputStream(client.getInputStream());
            client.getOutputStream().write(new Order(1001, 320, 2, "tea").toBytes());
            client.getOutputStream().write(largest.toBytes());

            assertThat(in.readInt()).isEqualTo(1001);
            assertThat(in.readLong()).isEqualTo(640);
            assertThat(Integer.toUnsignedLong(in.readInt())).isEqualTo(Order.U32);
            assertThat(in.readLong()).isEqualTo(Order.U32 * 0xffff);
        }
    }

    @Test
    void closesTheConnectionAtAnotherVersion() throws IOException {
        byte[] order = new Order(1, 320, 1, "tea").toBytes();
        order[2] = 2;

        try (Socket client = connect()) {
            client.getOutputStream().write(order);

            // end of stream, or a reset when bytes were still unread
            int answer;
            try {
                answer = client.getInputStream().read();
            } catch (java.net.SocketException reset) {
                answer = -1;
            }
            assertThat(answer).isEqualTo(-1);
        }
    }

    /** A client of a shop that serves this one connection. */
    private static Socket connect() throws IOException {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 1, loopback)) {
            Socket client = new Socket(loopback, listener.getLocalPort());
            Socket accepted = listener.accept();
            Thread.ofVirtual().start(() -> BinaryShop.serve(accepted));
            return client;
        }
    }
}
