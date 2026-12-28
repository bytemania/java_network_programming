package com.net.ch6;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/** What both servers do with a request. The code may block, like most real code. */
final class Service {

    static Frame answer(Frame request, String user) {
        try {
            byte[] result = switch (request.type()) {
                case Frame.PING -> new byte[0];
                case Frame.ECHO -> request.payload();
                case Frame.WHOAMI -> user.getBytes(StandardCharsets.UTF_8);
                case Frame.WAIT -> {             // stands for a database query
                    Thread.sleep(ByteBuffer.wrap(request.payload()).getInt());
                    yield request.payload();
                }
                default -> throw new IllegalArgumentException("unknown request");
            };
            return new Frame(request.id(), Frame.OK, result);
        } catch (RuntimeException e) {
            return new Frame(request.id(), Frame.FAILED, new byte[0]);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Frame(request.id(), Frame.FAILED, new byte[0]);
        }
    }

    static byte[] millis(int n) {
        return ByteBuffer.allocate(4).putInt(n).array();
    }

    /** Sends one request of every kind, and one the service does not know. */
    static void main() {
        Frame[] requests = {
            new Frame(1, Frame.PING, new byte[0]),
            new Frame(2, Frame.ECHO, "hello".getBytes(StandardCharsets.UTF_8)),
            new Frame(3, Frame.WHOAMI, new byte[0]),
            new Frame(4, Frame.WAIT, millis(50)),
            new Frame(5, Frame.WAIT, new byte[1]),       // too short: FAILED
            new Frame(6, (byte) 99, new byte[0]),         // unknown: FAILED
        };
        for (Frame request : requests) {
            long start = System.nanoTime();
            Frame answer = answer(request, "alice");
            IO.println("request %d type %2d -> %-6s %d payload bytes, %d ms".formatted(
                    request.id(), request.type(), name(answer.type()), answer.payload().length,
                    (System.nanoTime() - start) / 1_000_000));
        }
    }

    private static String name(byte type) {
        return type == Frame.OK ? "OK" : type == Frame.FAILED ? "FAILED" : "type " + type;
    }
}
