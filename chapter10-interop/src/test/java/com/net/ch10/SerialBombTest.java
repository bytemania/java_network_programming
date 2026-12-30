package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.InvalidClassException;
import java.io.ObjectInputFilter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Small depths only: each further level doubles the time. */
@Timeout(20)
class SerialBombTest {

    @Test
    void eachLevelAddsOnlyAFewBytes() throws Exception {
        assertThat(SerialBomb.bomb(18)).hasSize(1068);
        assertThat(SerialBomb.bomb(20)).hasSize(1182);
    }

    @Test
    void aSmallDepthIsReadAndAFilterOnTheDepthRefusesTheRest() throws Exception {
        var filter = ObjectInputFilter.Config.createFilter("maxdepth=10");

        assertThat(SerialBomb.read(SerialBomb.bomb(8), filter)).isNotNegative();
        assertThatThrownBy(() -> SerialBomb.read(SerialBomb.bomb(26), filter))
                .isInstanceOf(InvalidClassException.class)
                .hasMessage("filter status: REJECTED");
    }
}
