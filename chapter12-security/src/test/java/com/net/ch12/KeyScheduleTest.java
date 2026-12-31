package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;

import org.junit.jupiter.api.Test;

class KeyScheduleTest {

    private static final byte[] SECRET = new byte[32];
    private static final byte[] FIRST = {1, 2};
    private static final byte[] SECOND = {3, 4};

    @Test
    void theSameInputGivesTheSameKeys() throws GeneralSecurityException {
        KeySchedule client = KeySchedule.of(SECRET, FIRST, SECOND);
        KeySchedule server = KeySchedule.of(SECRET, FIRST, SECOND);

        assertThat(client.hash()).isEqualTo(server.hash()).isEqualTo(
                MessageDigest.getInstance("SHA-256").digest(new byte[] {1, 2, 3, 4}));
        assertThat(client.toServer()).hasSize(44).isEqualTo(server.toServer());
        assertThat(client.toClient()).hasSize(44).isEqualTo(server.toClient());
        assertThat(client.toServer()).isNotEqualTo(client.toClient());
    }

    @Test
    void oneChangedByteInAHelloOrTheSecretChangesBothKeys()
            throws GeneralSecurityException {
        KeySchedule keys = KeySchedule.of(SECRET, FIRST, SECOND);
        byte[] otherSecret = SECRET.clone();
        otherSecret[0] = 1;

        for (KeySchedule other : new KeySchedule[] {
                KeySchedule.of(SECRET, new byte[] {1, 9}, SECOND),
                KeySchedule.of(SECRET, FIRST, new byte[] {3, 9}),
                KeySchedule.of(SECRET, SECOND, FIRST),
                KeySchedule.of(otherSecret, FIRST, SECOND)}) {
            assertThat(other.toServer()).isNotEqualTo(keys.toServer());
            assertThat(other.toClient()).isNotEqualTo(keys.toClient());
        }
    }
}
