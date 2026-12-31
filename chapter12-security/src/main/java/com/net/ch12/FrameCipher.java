package com.net.ch12;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Protects the frames of one direction. Frame: length (4), ciphertext, tag (16). */
final class FrameCipher {

    static final int HEAD = 4, TAG = 16, MAX = 16 * 1024 + 1 + TAG;

    private final Cipher cipher = Cipher.getInstance("ChaCha20-Poly1305");
    private final SecretKeySpec key;
    private final byte[] iv;
    private long counter;                            // the number of the next frame

    /** 44 secret bytes: 32 for the key, and 12 for the nonces. */
    FrameCipher(byte[] secret) throws GeneralSecurityException {
        key = new SecretKeySpec(secret, 0, 32, "ChaCha20");
        iv = Arrays.copyOfRange(secret, 32, 44);
    }

    /** Encrypts the next frame: the length, the encrypted text and the tag. */
    byte[] seal(byte[] plain) throws GeneralSecurityException {
        byte[] head = ByteBuffer.allocate(HEAD).putInt(plain.length + TAG).array();
        start(Cipher.ENCRYPT_MODE, head);
        byte[] frame = Arrays.copyOf(head, HEAD + plain.length + TAG);
        cipher.doFinal(plain, 0, plain.length, frame, HEAD);
        return frame;
    }

    /** Throws AEADBadTagException if one bit is wrong. */
    byte[] open(byte[] frame) throws GeneralSecurityException {
        start(Cipher.DECRYPT_MODE, Arrays.copyOf(frame, HEAD));
        return cipher.doFinal(frame, HEAD, frame.length - HEAD);
    }

    /** Sets up the cipher for the next frame, with its own nonce, and counts it. */
    private void start(int mode, byte[] head) throws GeneralSecurityException {
        ByteBuffer nonce = ByteBuffer.wrap(iv.clone());
        nonce.putLong(4, nonce.getLong(4) ^ counter);
        counter++;
        cipher.init(mode, key, new IvParameterSpec(nonce.array()));
        cipher.updateAAD(head);                      // readable, but protected
    }
}
