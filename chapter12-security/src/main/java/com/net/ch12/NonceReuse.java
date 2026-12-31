package com.net.ch12;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

/** The program starts again with the same key, and counts from zero again. */
public class NonceReuse {

    static void main() throws GeneralSecurityException {
        byte[] secret = new byte[44];
        new SecureRandom().nextBytes(secret);
        FrameCipher before = new FrameCipher(secret);
        FrameCipher after = new FrameCipher(secret);     // the restart
        byte[] first = before.seal(bytes("price list of today: 3.20"));
        byte[] second = after.seal(bytes("the secret PIN is 4711..."));

        // The attacker has both frames and the public price list, but no key.
        byte[] known = bytes("price list of today: 3.20");
        byte[] found = new byte[known.length];
        for (int i = 0; i < found.length; i++) {
            found[i] = (byte) (first[FrameCipher.HEAD + i]
                    ^ second[FrameCipher.HEAD + i] ^ known[i]);
        }
        IO.println("found: " + new String(found, StandardCharsets.UTF_8));
    }

    static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
