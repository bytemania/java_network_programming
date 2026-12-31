package com.net.ch12;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.List;

/** An attacker changes the frames. What does the receiver notice? */
public class FrameAttacks {

    static void main() throws GeneralSecurityException {
        byte[] secret = new byte[44];
        new SecureRandom().nextBytes(secret);
        FrameCipher sender = new FrameCipher(secret);
        byte[] a = sender.seal(bytes("one tea"));
        byte[] b = sender.seal(bytes("two teas"));
        byte[] c = sender.seal(bytes("end"));
        byte[] bit = a.clone();
        bit[6] ^= 1;
        byte[] length = a.clone();
        length[3] ^= 1;

        receive("untouched", secret, List.of(a, b, c));
        receive("one bit changed", secret, List.of(bit, b, c));
        receive("length changed", secret, List.of(length, b, c));
        receive("sent twice", secret, List.of(a, a, b, c));
        receive("exchanged", secret, List.of(b, a, c));
        receive("one removed", secret, List.of(a, c));
        receive("end cut off", secret, List.of(a, b));
    }

    /** A new receiver opens the frames in this order, and stops at the first bad one. */
    static void receive(String name, byte[] secret, List<byte[]> frames)
            throws GeneralSecurityException {
        FrameCipher receiver = new FrameCipher(secret);
        StringBuilder result = new StringBuilder();
        for (byte[] frame : frames) {
            try {
                String text = new String(receiver.open(frame),
                        StandardCharsets.UTF_8);
                result.append('[').append(text).append("] ");
            } catch (GeneralSecurityException e) {
                result.append(e.getClass().getSimpleName());
                break;                                   // never go on after this
            }
        }
        IO.println("%-16s %s".formatted(name, result));
    }

    static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
