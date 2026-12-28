package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class PuzzleTest {

    private static final byte[] KEY = new byte[32];
    private static final long MINUTE = 1_000;

    private static InetSocketAddress client(String address, int port) {
        return new InetSocketAddress(InetAddress.ofLiteral(address), port);
    }

    private static long zeroBits(byte[] question, long answer)
            throws NoSuchAlgorithmException {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        sha.update(question);
        byte[] hash = sha.digest(ByteBuffer.allocate(8).putLong(answer).array());
        return Long.numberOfLeadingZeros(ByteBuffer.wrap(hash).getLong());
    }

    @Test
    void theSameConnectionAndMinuteGiveTheSameQuestionOf16Bytes() {
        InetSocketAddress client = client("192.0.2.7", 50_000);
        byte[] question = new Puzzle(KEY, 8).question(client, MINUTE);
        assertThat(question).hasSize(16)
                .isEqualTo(new Puzzle(KEY, 8).question(client, MINUTE));
    }

    @Test
    void addressPortMinuteAndKeyAllChangeTheQuestion() {
        Puzzle puzzle = new Puzzle(KEY, 8);
        byte[] question = puzzle.question(client("192.0.2.7", 50_000), MINUTE);
        byte[] otherKey = new byte[32];
        Arrays.fill(otherKey, (byte) 1);
        assertThat(question)
                .isNotEqualTo(puzzle.question(client("192.0.2.8", 50_000), MINUTE))
                .isNotEqualTo(puzzle.question(client("192.0.2.7", 50_001), MINUTE))
                .isNotEqualTo(puzzle.question(client("192.0.2.7", 50_000), MINUTE + 1))
                .isNotEqualTo(new Puzzle(otherKey, 8)
                        .question(client("192.0.2.7", 50_000), MINUTE));
    }

    @Test
    void theSolutionIsTheSmallestNumberWithEnoughZeroBits() throws Exception {
        InetSocketAddress client = client("2001:db8::1", 443);
        Puzzle puzzle = new Puzzle(KEY, 10);
        byte[] question = puzzle.question(client, MINUTE);
        long answer = Puzzle.solve(question, 10);
        assertThat(zeroBits(question, answer)).isGreaterThanOrEqualTo(10);
        for (long smaller = 0; smaller < answer; smaller++) {
            assertThat(zeroBits(question, smaller)).isLessThan(10);
        }
        assertThat(puzzle.check(client, MINUTE, answer)).isTrue();
    }
}
