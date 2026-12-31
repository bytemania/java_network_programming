package com.net.ch4;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ProtocolException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.function.Consumer;

/** A Heartbleed-style over-read of a reused buffer, and its fix. */
public class BufferOverRead {

    static final byte LOGIN = 1, ECHO = 2;

    static void main() throws Exception {
        for (boolean fixed : new boolean[] {false, true}) {
            IO.println(fixed ? "fixed server:" : "vulnerable server:");
            exchange(fixed, new Pool(), IO::println);
        }
    }

    /** The pooled buffer that every request is read into and that is never reallocated. */
    record Pool(ByteBuffer buffer) {
        Pool() {
            this(ByteBuffer.allocate(1024));
        }
    }

    /**
     * Alice logs in, then someone sends an echo request that claims 40 bytes and sends 2.
     *
     * @return what the echo reply held, with unprintable bytes shown as dots
     */
    static String exchange(boolean fixed, Pool pool, Consumer<String> log) throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback)) {
            Thread server = Thread.ofVirtual().start(() -> serve(listener, fixed, pool, log));
            send(listener, LOGIN, "user=alice;password=correct horse", 0, log);
            String reply = send(listener, ECHO, "hi", 40, log);   // claims 40 bytes, sends 2
            server.join();
            return reply;
        }
    }

    /** Record: [length u16][type u8][claimed u16][payload]. */
    static String send(ServerSocket listener, byte type, String text, int claimed,
            Consumer<String> log) throws IOException {
        byte[] payload = text.getBytes(StandardCharsets.US_ASCII);
        ByteBuffer r = ByteBuffer.allocate(5 + payload.length);
        int stated = claimed > 0 ? claimed : payload.length;
        r.putShort((short) (3 + payload.length)).put(type)
                .putShort((short) stated).put(payload);
        int port = listener.getLocalPort();
        try (Socket s = new Socket(listener.getInetAddress(), port)) {
            OutputStream out = s.getOutputStream();
            out.write(r.array());
            s.shutdownOutput();
            byte[] reply = s.getInputStream().readAllBytes();
            if (type == ECHO) {
                String shown = new String(reply, StandardCharsets.ISO_8859_1)
                        .replaceAll("[^\\x20-\\x7e]", ".");
                log.accept("  echo reply: \"" + shown + "\"");
                return shown;
            }
            return "";
        }
    }

    static void serve(ServerSocket listener, boolean fixed, Pool pool,
            Consumer<String> log) {
        ByteBuffer pooled = pool.buffer();
        for (int i = 0; i < 2; i++) {
            try (Socket s = listener.accept()) {
                DataInputStream in = new DataInputStream(s.getInputStream());
                int length = in.readUnsignedShort();
                if (fixed && (length < 3 || length > pooled.capacity())) {
                    throw new ProtocolException("record length " + length);
                }
                pooled.clear();
                in.readFully(pooled.array(), 0, length);   // record into the pool
                pooled.limit(length);
                byte type = pooled.get();
                int claimed = pooled.getShort() & 0xffff;
                if (type == ECHO) {
                    if (fixed && claimed > pooled.remaining()) {
                        log.accept("  rejected: claimed " + claimed
                                + " bytes, record holds " + pooled.remaining());
                        continue;
                    }
                    byte[] echo = Arrays.copyOfRange(pooled.array(), 3, 3 + claimed);
                    s.getOutputStream().write(echo);   // array() ignores the limit
                }
            } catch (IOException e) {
                log.accept("  server: " + e);
            } finally {
                if (fixed) {
                    Arrays.fill(pooled.array(), (byte) 0); // nothing left behind
                }
            }
        }
    }
}
