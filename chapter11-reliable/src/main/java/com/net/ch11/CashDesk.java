package com.net.ch11;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** Takes payments. Request: number (8 bytes), cents (4). Answer: receipt (8). */
class CashDesk implements AutoCloseable {

    static final long REFUSED = -1;

    private final ServerSocket listener =
            new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    private final int bankMillis;
    private long charged;
    private long receipts;

    /** The bank needs some time for each payment. */
    CashDesk(int bankMillis) throws IOException {
        this.bankMillis = bankMillis;
        Thread.ofVirtual().start(this::accept);
    }

    /** Handles one request. Better desks override this method. */
    long pay(long number, int cents) throws IOException {
        return charge(cents);
    }

    /** Takes the money, after the time that the bank needs. Returns the receipt. */
    final long charge(int cents) throws IOException {
        try {
            Thread.sleep(bankMillis);
        } catch (InterruptedException e) {
            throw new InterruptedIOException();
        }
        synchronized (this) {
            charged += cents;
            return ++receipts;
        }
    }

    /** All the cents that were taken. */
    final synchronized long charged() {
        return charged;
    }

    final int port() {
        return listener.getLocalPort();
    }

    private void accept() {
        try {
            while (true) {
                Socket s = listener.accept();
                Thread.ofVirtual().start(() -> serve(s));
            }
        } catch (IOException e) {
            // closed
        }
    }

    private void serve(Socket s) {
        try (s) {
            s.setSoTimeout(5_000);
            DataInputStream in = new DataInputStream(s.getInputStream());
            long number = in.readLong();
            int cents = in.readInt();
            long receipt = cents > 0 ? pay(number, cents) : REFUSED;
            new DataOutputStream(s.getOutputStream()).writeLong(receipt);
        } catch (IOException e) {
            // the client has gone, or it sent only half a request
        }
    }

    @Override
    public void close() throws IOException {
        listener.close();
    }
}
