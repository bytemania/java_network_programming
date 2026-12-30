package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class NumbersTest {

    @Test
    void oneValueHasSeveralReadings() {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            Numbers.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "ff ff ff 38 is",
                "  signed int       -200",
                "  unsigned int     4294967096",
                "  little-endian    956301311",
                "  float            NaN",
                "one byte c8:       -56 or 200",
                "id as a long       9007199254740993",
                "id as a double     9007199254740992",
                "ten cents + twenty 0.30000000000000004",
                "BigDecimal         0.30",
                "as seconds         2027-01-15T08:00:00Z",
                "as milliseconds    1970-01-21T20:00:00Z",
                "largest signed int 2038-01-19T03:14:07Z");
    }
}
