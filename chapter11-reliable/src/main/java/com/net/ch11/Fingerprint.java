package com.net.ch11;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import org.bouncycastle.crypto.digests.TupleHash;

/** Is this the same request as before? Compare short fingerprints. */
public class Fingerprint {

    static void main() throws NoSuchAlgorithmException {
        String[][] requests = {
            {"anna", "320", "2 tea"},                // the first request
            {"anna", "320", "2 tea"},                // the same again
            {"anna", "3202", " tea"},                // ten times as expensive
        };
        for (String[] fields : requests) {
            IO.println(Arrays.toString(fields));
            IO.println("  SHA-256    " + hex(joined(fields)));
            IO.println("  TupleHash  " + hex(tuple(fields)));
        }
    }

    /** Wrong: the borders between the fields are lost. */
    static byte[] joined(String... fields) throws NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (String f : fields) {
            digest.update(f.getBytes(StandardCharsets.UTF_8));
        }
        return digest.digest();
    }

    /** Right: TupleHash puts the length in front of each field. */
    static byte[] tuple(String... fields) {
        byte[] purpose = "tea shop payment".getBytes(StandardCharsets.UTF_8);
        TupleHash hash = new TupleHash(128, purpose, 256);
        for (String f : fields) {
            byte[] bytes = f.getBytes(StandardCharsets.UTF_8);
            hash.update(bytes, 0, bytes.length);     // one call for each field
        }
        byte[] result = new byte[hash.getDigestSize()];
        hash.doFinal(result, 0);
        return result;
    }

    /** The first 12 bytes are enough to see a difference. */
    static String hex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes, 0, 12) + "...";
    }
}
