package com.net.ch10;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;

/** A shop with a binary protocol. It answers each order with its total. */
public class BinaryShop {

    static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 7200;
        try (ServerSocket listener = new ServerSocket(port, 50,
                InetAddress.getLoopbackAddress())) {
            while (true) {
                Socket client = listener.accept();
                Thread.startVirtualThread(() -> serve(client));
            }
        }
    }

    /** Reads order after order, and answers each with its number and its total. */
    static void serve(Socket client) {
        try (client) {
            client.setSoTimeout(60_000);
            DataInputStream in = new DataInputStream(
                    new BufferedInputStream(client.getInputStream()));
            while (true) {
                Order order = Order.read(in);
                IO.println(order);
                client.getOutputStream().write(ByteBuffer.allocate(12)
                        .putInt((int) order.id())
                        .putLong(order.cents() * order.quantity()).array());
            }
        } catch (IOException e) {
            IO.println("closed: " + e);
        }
    }
}
