package com.net.ch9;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

/** Accepts every client on port 7070, but never reads and never closes. */
public class LazyShop {

    static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 7070;
        List<Socket> clients = new ArrayList<>();
        try (ServerSocket listener =
                new ServerSocket(port, 50, InetAddress.getLoopbackAddress())) {
            IO.println("process " + ProcessHandle.current().pid());
            while (true) {
                clients.add(listener.accept());      // and nothing else
            }
        }
    }
}
