package com.net.ch4;

import java.io.BufferedOutputStream;
import java.io.BufferedWriter;
import java.io.DataOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/** How many writes reach the socket through each stack, and who hides errors. */
public class StreamStack {

    /** Counts the write calls that reach the socket's own stream. */
    static final class Counter extends FilterOutputStream {
        int calls;
        long bytes;

        Counter(OutputStream out) {
            super(out);
        }

        @Override
        public void write(int b) throws IOException {
            calls++;
            bytes++;
            out.write(b);
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            calls++;
            bytes += len;
            out.write(b, off, len);
        }
    }

    static void main() throws Exception {
        run(IO::println);
    }

    static void run(Consumer<String> log) throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        byte[] body = "hello, framing".getBytes(StandardCharsets.US_ASCII);
        try (ServerSocket listener = new ServerSocket(0, 50, loopback);
                Socket client = new Socket(loopback, listener.getLocalPort());
                Socket server = listener.accept()) {
            Thread.ofVirtual().start(() -> drain(server));
            OutputStream raw = client.getOutputStream();

            Counter c = new Counter(raw);
            DataOutputStream d = new DataOutputStream(c);
            d.writeInt(body.length);
            d.writeBytes("hello, framing");              // one call per character
            log.accept(report("DataOutputStream, writeInt + writeBytes", c));

            c = new Counter(raw);
            d = new DataOutputStream(c);
            d.writeInt(body.length);
            d.write(body);
            log.accept(report("DataOutputStream, writeInt + write(byte[])", c));

            c = new Counter(raw);
            d = new DataOutputStream(new BufferedOutputStream(c));
            d.writeInt(body.length);
            d.write(body);
            log.accept(report("Buffered, before flush", c));
            d.flush();
            log.accept(report("Buffered, after flush", c));

            c = new Counter(raw);
            PrintWriter p = new PrintWriter(new OutputStreamWriter(c,
                    StandardCharsets.US_ASCII), true);
            p.println("hello, framing");
            log.accept(report("PrintWriter with autoflush, println", c));

            // Errors: close the peer, then keep writing
            reset(server);                                // the peer resets
            Thread.sleep(100);
            for (int i = 1; i <= 3; i++) {
                p.println("line " + i);                   // no exception, ever
            }
            log.accept("PrintWriter after reset: no exception,"
                    + " checkError() = " + p.checkError());
            Writer w = new BufferedWriter(new OutputStreamWriter(raw,
                    StandardCharsets.US_ASCII));
            try {
                w.write("line 4\n");
                w.flush();
            } catch (IOException e) {
                log.accept("BufferedWriter after reset: " + e);
            }
        }
    }

    static String report(String what, Counter c) {
        return "%-43s %2d write call(s), %2d bytes".formatted(what, c.calls, c.bytes);
    }

    static void reset(Socket s) throws IOException {
        s.setSoLinger(true, 0);                           // close sends RST
        s.close();
    }

    static void drain(Socket s) {
        try {
            s.getInputStream().transferTo(OutputStream.nullOutputStream());
        } catch (IOException e) {
            // closed
        }
    }
}
