package com.net.ch12;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;
import org.bouncycastle.util.Arrays;

/** Both answers say "no" and have the same length. Only the time is different. */
public class TimingLeak {

    static final byte[] SALT = "sixteen bytes...".getBytes(StandardCharsets.UTF_8);
    static final Map<String, byte[]> USERS = Map.of("anna", hash("correct horse"));
    static final byte[] NOBODY = hash("a password that nobody has");

    static void main() {
        for (int i = 0; i < 5; i++) {
            login("anna", "wrong");                      // warm up
        }
        for (String user : new String[] {"anna", "bert"}) {
            IO.println("%s: quick no %5.1f ms, slow no %5.1f ms".formatted(user,
                    millis(() -> login(user, "wrong")),
                    millis(() -> loginSameTime(user, "wrong"))));
        }
    }

    /** An unknown user is answered at once, so the time tells that there is no account. */
    static boolean login(String user, String password) {
        byte[] expected = USERS.get(user);
        if (expected == null) {
            return false;                                // quick: it betrays itself
        }
        return Arrays.constantTimeAreEqual(expected, hash(password));
    }

    /** Hashes for unknown users too: every "no" takes the same time. */
    static boolean loginSameTime(String user, String password) {
        byte[] expected = USERS.getOrDefault(user, NOBODY);
        // The same work for everybody
        boolean same = Arrays.constantTimeAreEqual(expected, hash(password));
        return same && USERS.containsKey(user);
    }

    /** Argon2id, slow on purpose: 19 MiB and two passes. */
    static byte[] hash(String password) {
        Argon2BytesGenerator argon = new Argon2BytesGenerator();
        argon.init(new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withSalt(SALT).withMemoryAsKB(19 * 1024).withIterations(2)
                .withParallelism(1).build());
        byte[] result = new byte[32];
        argon.generateBytes(password.getBytes(StandardCharsets.UTF_8), result);
        return result;
    }

    /** The median time of eleven runs, in milliseconds. */
    static double millis(Runnable work) {
        long[] times = new long[11];
        for (int i = 0; i < times.length; i++) {
            long start = System.nanoTime();
            work.run();
            times[i] = System.nanoTime() - start;
        }
        java.util.Arrays.sort(times);
        return times[times.length / 2] / 1e6;            // the median
    }
}
