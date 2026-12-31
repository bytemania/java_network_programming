package com.net.ch12;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.crypto.KDF;
import javax.crypto.spec.HKDFParameterSpec;

/** From the shared secret, and all that was said in the open, to the keys. */
record KeySchedule(byte[] hash, byte[] toServer, byte[] toClient) {

    /** Both sides give the same secret and hellos, in the same order. */
    static KeySchedule of(byte[] secret, byte[] firstHello, byte[] secondHello)
            throws GeneralSecurityException {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        sha.update(firstHello);
        byte[] hash = sha.digest(secondHello);
        byte[] label = "tea channel 1 ".getBytes(StandardCharsets.UTF_8);
        byte[] both = KDF.getInstance("HKDF-SHA256").deriveData(
                HKDFParameterSpec.ofExtract().addIKM(secret)
                        .thenExpand(HybridExchange.join(label, hash), 88));
        return new KeySchedule(hash, Arrays.copyOf(both, 44),
                Arrays.copyOfRange(both, 44, 88));
    }
}
