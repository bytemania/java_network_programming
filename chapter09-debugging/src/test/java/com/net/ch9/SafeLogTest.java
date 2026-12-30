package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SafeLogTest {

    @Test
    void keepsOrdinaryTextInQuotes() {
        assertThat(SafeLog.clean("bob smith ~!")).isEqualTo("\"bob smith ~!\"");
        assertThat(SafeLog.clean("")).isEqualTo("\"\"");
    }

    @Test
    void aLineBreakCannotStartASecondLine() {
        String cleaned = SafeLog.clean("bob\r\nadmin");

        assertThat(cleaned).isEqualTo("\"bob\\u000d\\u000aadmin\"");
        assertThat(cleaned.lines()).hasSize(1);
    }

    @Test
    void showsQuotesBackslashesAndOtherCharactersAsNumbers() {
        // A quote would end the value early; a backslash would fake a number
        assertThat(SafeLog.clean("\"\\")).isEqualTo("\"\\u0022\\u005c\"");
        assertThat(SafeLog.clean("\u001b\u007f\u2028"))
                .isEqualTo("\"\\u001b\\u007f\\u2028\"");
    }

    @Test
    void cutsAfterFortyCharactersAndSaysHowLongItWas() {
        assertThat(SafeLog.clean("x".repeat(40))).isEqualTo('"' + "x".repeat(40) + '"');
        assertThat(SafeLog.clean("x".repeat(41)))
                .isEqualTo('"' + "x".repeat(40) + "\"... 41");
    }
}
