package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TwoReadersTest {

    private static final String REPEATED = "to=anna;amount=50;amount=5000";

    @Test
    void oneReaderTakesTheFirstFieldAndTheOtherTheLast() {
        assertThat(TwoReaders.first(REPEATED, "amount")).isEqualTo("50");
        assertThat(TwoReaders.last(REPEATED)).containsEntry("amount", "5000");
        assertThat(TwoReaders.first("to=anna", "amount")).isEqualTo("0");
    }

    @Test
    void theStrictReaderRefusesRepeatedAndBadFields() {
        assertThat(TwoReaders.strict("to=anna;amount=50")).isEqualTo("accepted");
        assertThat(TwoReaders.strict(REPEATED))
                .isEqualTo("refused, bad or repeated field \"amount\"");
        assertThat(TwoReaders.strict("to=anna;amount"))
                .isEqualTo("refused, bad or repeated field \"amount\"");
    }
}
