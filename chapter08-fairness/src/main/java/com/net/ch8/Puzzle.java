package com.net.ch8;

import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.bouncycastle.crypto.macs.KMAC;
import org.bouncycastle.crypto.params.KeyParameter;

/** Expensive for the client, cheap for the server, which remembers nothing. */
final class Puzzle {

    private static final byte[] PURPOSE =
            "puzzle".getBytes(StandardCharsets.US_ASCII);
    private final KeyParameter key;                // known only to the server
    private final int bits;

    Puzzle(byte[] key, int bits) {
        this.key = new KeyParameter(key);
        this.bits = bits;
    }

    /** Different for every connection, and in every minute. */
    byte[] question(InetSocketAddress client, long minute) {
        byte[] address = client.getAddress().getAddress();
        byte[] data = ByteBuffer.allocate(address.length + 12)
                .put(address).putInt(client.getPort()).putLong(minute).array();
        KMAC mac = new KMAC(128, PURPOSE);
        mac.init(key);
        mac.update(data, 0, data.length);
        byte[] question = new byte[16];
        mac.doFinal(question, 0, question.length);
        return question;
    }

    /** The client's part: try one number after the other. */
    static long solve(byte[] question, int bits) {
        long answer = 0;
        while (zeroBits(question, answer) < bits) {
            answer++;
        }
        return answer;
    }

    /** The server's part: compute the question again, and hash once. */
    boolean check(InetSocketAddress client, long minute, long answer) {
        return zeroBits(question(client, minute), answer) >= bits;
    }

    /** The number of zero bits at the start of SHA-256(question, answer). */
    private static int zeroBits(byte[] question, long answer) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update(question);
            byte[] hash = sha.digest(ByteBuffer.allocate(8).putLong(answer).array());
            return Long.numberOfLeadingZeros(ByteBuffer.wrap(hash).getLong());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
