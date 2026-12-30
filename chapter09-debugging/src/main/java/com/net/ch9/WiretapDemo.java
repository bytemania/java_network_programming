package com.net.ch9;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * A client with a mistake. The wiretap shows which one.
 * The mistake is on purpose: the server answers with writeInt, the client reads with readUTF.
 */
public class WiretapDemo {

    static void main() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 5, loopback);
             Wiretap tap = new Wiretap(listener.getLocalPort(), System.out);
             Socket s = new Socket(loopback, tap.port())) {      // not the server!
            Thread.ofVirtual().start(() -> serve(listener));
            s.setSoTimeout(1_000);
            ask(s, "price of tea");
            ask(s, "price of coffee");
        }
    }

    static void ask(Socket s, String question) {
        String result;
        try {
            new DataOutputStream(s.getOutputStream()).writeUTF(question);
            result = "\"" + new DataInputStream(s.getInputStream()).readUTF() + "\"";
        } catch (IOException e) {
            result = e.toString();
        }
        IO.println("client: " + question + " = " + result);
    }

    static void serve(ServerSocket listener) {
        try (Socket s = listener.accept()) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            while (true) {
                out.writeInt(in.readUTF().endsWith("tea") ? 250 : 320);   // cents
            }
        } catch (IOException e) {
            // the client has gone
        }
    }
}
