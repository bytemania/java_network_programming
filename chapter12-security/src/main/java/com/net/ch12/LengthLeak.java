package com.net.ch12;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/** The answers are encrypted. The observer sees only how long they are. */
public class LengthLeak {

    static final Map<String, String> PAGES = new TreeMap<>(Map.of(
            "Assam", "Assam, 3.20. Strong and dark, from the north-east of India.",
            "Darjeeling", "Darjeeling, 4.50. Light and fine.",
            "Earl Grey", "Earl Grey, 3.80. Black tea with bergamot oil.",
            "Sleep well", "Sleep well, 5.10. For people who cannot sleep at night."
                    + " Ask your doctor first."));

    static void main() throws GeneralSecurityException {
        observe("as it is", 1);
        observe("padded", 256);
    }

    /** Learns the length of each page first, then recognises the pages by their length. */
    static void observe(String title, int block) throws GeneralSecurityException {
        byte[] secret = new byte[44];
        new SecureRandom().nextBytes(secret);
        FrameCipher server = new FrameCipher(secret);
        Map<Integer, String> table = new TreeMap<>();    // made by asking the shop
        for (String tea : PAGES.keySet()) {
            int length = server.seal(page(tea, block)).length;
            table.merge(length, tea, (a, b) -> a + " or " + b);
        }
        IO.println(title);
        for (String tea : PAGES.keySet()) {              // now a customer asks
            int length = server.seal(page(tea, block)).length;
            IO.println("  a frame of %3d bytes: %s".formatted(length,
                    table.get(length)));
        }
    }

    /** Fills the text with zeros up to a multiple of the block size. */
    static byte[] page(String tea, int block) {
        byte[] text = PAGES.get(tea).getBytes(StandardCharsets.UTF_8);
        return Arrays.copyOf(text, (text.length + block - 1) / block * block);
    }
}
