package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;

import org.junit.jupiter.api.Test;

class FingerprintTest {

    @Test
    void onlyTupleHashSeesWhereAFieldEnds() throws NoSuchAlgorithmException {
        String[] asked = {"anna", "320", "2 tea"};
        String[] dearer = {"anna", "3202", " tea"};

        assertThat(Fingerprint.joined(dearer)).isEqualTo(Fingerprint.joined(asked));
        assertThat(Fingerprint.tuple(dearer)).isNotEqualTo(Fingerprint.tuple(asked));
        assertThat(Fingerprint.tuple(asked.clone())).isEqualTo(Fingerprint.tuple(asked))
                .hasSize(32);
        assertThat(Fingerprint.tuple("ab", "")).isNotEqualTo(Fingerprint.tuple("ab"));
    }

    @Test
    void printsTheFingerprintsOfTheBook() throws NoSuchAlgorithmException {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            Fingerprint.main();
        } finally {
            System.setOut(original);
        }

        String sha = "  SHA-256    911e089cf8e4a48c27a47d97...";
        String same = "  TupleHash  952bd8291dd8952fb7909e24...";
        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "[anna, 320, 2 tea]", sha, same,
                "[anna, 320, 2 tea]", sha, same,
                "[anna, 3202,  tea]", sha, "  TupleHash  9e18c231d2f451445cafd669...");
    }
}
