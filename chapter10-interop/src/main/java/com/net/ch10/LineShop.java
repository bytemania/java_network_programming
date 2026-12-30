package com.net.ch10;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;

/** A shop with a text protocol. You can talk to it with nc. */
public class LineShop {

    static final int MAX_LINE = 200;                          // bytes
    static final Map<String, Integer> CENTS = Map.of(
            "tea", 320, "th\u00e9 vert", 410);

    static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 7100;
        try (ServerSocket listener = new ServerSocket(port, 50,
                InetAddress.getLoopbackAddress())) {
            while (true) {
                Socket client = listener.accept();
                Thread.startVirtualThread(() -> serve(client));
            }
        }
    }

    /** Answers line by line until the client goes. */
    static void serve(Socket client) {
        try (client) {
            client.setSoTimeout(60_000);
            InputStream in = new BufferedInputStream(client.getInputStream());
            OutputStream out = client.getOutputStream();
            for (byte[] line; (line = readLine(in)) != null; ) {
                out.write((answer(line) + "\r\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            IO.println("closed: " + e.getMessage());
        }
    }

    /** A line ends with LF. A CR directly before it is dropped. */
    static byte[] readLine(InputStream in) throws IOException {
        byte[] line = new byte[MAX_LINE];
        for (int n = 0; ; n++) {
            int b = in.read();
            if (b < 0) {
                return null;                          // half a line is no line
            }
            if (b == '\n') {
                int end = n > 0 && line[n - 1] == '\r' ? n - 1 : n;
                return Arrays.copyOf(line, end);
            }
            if (n == MAX_LINE) {
                throw new IOException("line longer than " + MAX_LINE + " bytes");
            }
            line[n] = (byte) b;
        }
    }

    /** The commands: PRICE tea, and ORDER number tea. */
    static String answer(byte[] line) {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .decode(ByteBuffer.wrap(line)).toString();
        } catch (CharacterCodingException e) {
            return "ERR not UTF-8";
        }
        String[] word = text.split(" ", 2);
        if (word.length == 2 && word[0].equals("PRICE")) {
            Integer cents = CENTS.get(word[1]);
            return cents == null ? "ERR no such tea" : "OK " + cents;
        }
        if (word.length == 2 && word[0].equals("ORDER")) {
            String[] rest = word[1].split(" ", 2);
            if (rest.length < 2 || !rest[0].matches("[1-9][0-9]{0,3}")) {
                return "ERR number from 1 to 9999";
            }
            Integer cents = CENTS.get(rest[1]);
            return cents == null ? "ERR no such tea"
                    : "OK " + cents * Integer.parseInt(rest[0]);
        }
        return "ERR unknown command";
    }
}
