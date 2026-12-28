package com.net.ch6;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Map;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters;
import org.bouncycastle.crypto.signers.Ed25519ctxSigner;
import org.bouncycastle.util.Arrays;

/** The client proves that it has a private key by signing a fresh challenge. */
final class Login {

    private static final byte[] CONTEXT =
            "com.net.ch6 login v1".getBytes(StandardCharsets.US_ASCII);
    private static final SecureRandom RANDOM = new SecureRandom();

    static Ed25519PrivateKeyParameters newKey() {
        return new Ed25519PrivateKeyParameters(RANDOM);
    }

    /** The name under which a server stores the public key of a user. */
    static String id(Ed25519PrivateKeyParameters key) {
        return HexFormat.of().formatHex(key.generatePublicKey().getEncoded());
    }

    static byte[] challenge() {
        byte[] challenge = new byte[32];
        RANDOM.nextBytes(challenge);
        return challenge;
    }

    /** The client's answer: 32 bytes of public key and 64 bytes of signature. */
    static byte[] answer(Ed25519PrivateKeyParameters key, byte[] challenge) {
        Ed25519ctxSigner signer = new Ed25519ctxSigner(CONTEXT);
        signer.init(true, key);
        signer.update(challenge, 0, challenge.length);
        return Arrays.concatenate(key.generatePublicKey().getEncoded(),
                signer.generateSignature());
    }

    /** The name of the user, or null. Only keys that are listed can log in. */
    static String verify(Map<String, String> users, byte[] challenge, byte[] answer) {
        if (answer.length != 32 + 64) {
            return null;
        }
        String user = users.get(HexFormat.of().formatHex(answer, 0, 32));
        if (user == null) {
            return null;
        }
        Ed25519ctxSigner verifier = new Ed25519ctxSigner(CONTEXT);
        verifier.init(false, new Ed25519PublicKeyParameters(answer, 0));
        verifier.update(challenge, 0, challenge.length);
        return verifier.verifySignature(Arrays.copyOfRange(answer, 32, 96))
                ? user : null;
    }

    /** A login of alice, and three that fail: a stranger, an old challenge, a bad length. */
    static void main() {
        Ed25519PrivateKeyParameters alice = newKey();
        Map<String, String> users = Map.of(id(alice), "alice");
        byte[] challenge = challenge();
        byte[] answer = answer(alice, challenge);
        IO.println("answer: %d bytes (32 key + 64 signature)".formatted(answer.length));
        IO.println("alice, fresh challenge   -> " + verify(users, challenge, answer));
        IO.println("stranger's key           -> "
                + verify(users, challenge, answer(newKey(), challenge)));
        IO.println("answer to old challenge  -> " + verify(users, challenge(), answer));
        IO.println("answer of 95 bytes       -> "
                + verify(users, challenge, java.util.Arrays.copyOf(answer, 95)));
    }
}
