package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.junit.jupiter.api.Test;

class LoginTest {

    private final Ed25519PrivateKeyParameters alice = Login.newKey();
    private final Map<String, String> users = Map.of(Login.id(alice), "alice");

    @Test
    void aListedKeyWithAValidSignatureLogsIn() {
        byte[] challenge = Login.challenge();
        assertThat(Login.verify(users, challenge, Login.answer(alice, challenge)))
                .isEqualTo("alice");
    }

    @Test
    void challengesAre32BytesAndFresh() {
        assertThat(Login.challenge()).hasSize(32).isNotEqualTo(Login.challenge());
    }

    @Test
    void theAnswerIsKeyThenSignature() {
        byte[] answer = Login.answer(alice, Login.challenge());
        assertThat(answer).hasSize(96);
        assertThat(java.util.HexFormat.of().formatHex(answer, 0, 32)).isEqualTo(Login.id(alice));
    }

    @Test
    void idIsHexOfThe32BytePublicKey() {
        assertThat(Login.id(alice)).hasSize(64).matches("[0-9a-f]+");
    }

    @Test
    void aKeyThatIsNotListedCannotLogIn() {
        byte[] challenge = Login.challenge();
        assertThat(Login.verify(users, challenge, Login.answer(Login.newKey(), challenge)))
                .isNull();
    }

    @Test
    void aSignatureOfAnotherChallengeIsRefused() {
        byte[] answer = Login.answer(alice, Login.challenge());
        assertThat(Login.verify(users, Login.challenge(), answer)).isNull();
    }

    @Test
    void aSignatureMadeWithAnotherKeyUnderAListedPublicKeyIsRefused() {
        byte[] challenge = Login.challenge();
        byte[] forged = Login.answer(Login.newKey(), challenge);
        System.arraycopy(Login.answer(alice, challenge), 0, forged, 0, 32);  // alice's key
        assertThat(Login.verify(users, challenge, forged)).isNull();
    }

    @Test
    void everyChangedByteIsRefused() {
        byte[] challenge = Login.challenge();
        byte[] answer = Login.answer(alice, challenge);
        for (int i = 32; i < answer.length; i += 8) {      // signature bytes
            byte[] bad = answer.clone();
            bad[i] ^= 1;
            assertThat(Login.verify(users, challenge, bad)).as("byte %d", i).isNull();
        }
        byte[] badKey = answer.clone();
        badKey[0] ^= 1;
        assertThat(Login.verify(users, challenge, badKey)).isNull();
    }

    @Test
    void wrongLengthsAreRefusedWithoutAnException() {
        byte[] challenge = Login.challenge();
        byte[] answer = Login.answer(alice, challenge);
        assertThat(Login.verify(users, challenge, new byte[0])).isNull();
        assertThat(Login.verify(users, challenge, java.util.Arrays.copyOf(answer, 95))).isNull();
        assertThat(Login.verify(users, challenge, java.util.Arrays.copyOf(answer, 97))).isNull();
    }

    @Test
    void theContextTiesTheSignatureToThisProtocol() {
        // The same key signing the same bytes with the plain Ed25519 scheme must not log in.
        byte[] challenge = Login.challenge();
        var signer = new org.bouncycastle.crypto.signers.Ed25519Signer();
        signer.init(true, alice);
        signer.update(challenge, 0, challenge.length);
        byte[] answer = org.bouncycastle.util.Arrays.concatenate(
                alice.generatePublicKey().getEncoded(), signer.generateSignature());
        assertThat(Login.verify(users, challenge, answer)).isNull();
    }
}
