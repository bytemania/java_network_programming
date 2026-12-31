package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The times depend on the computer, so only their order of size is checked. */
@Timeout(60)
class TimingLeakTest {

    @Test
    void bothLoginsAcceptOnlyTheRightPasswordOfAKnownUser() {
        assertThat(TimingLeak.login("anna", "correct horse")).isTrue();
        assertThat(TimingLeak.loginSameTime("anna", "correct horse")).isTrue();
        assertThat(TimingLeak.login("anna", "wrong")).isFalse();
        assertThat(TimingLeak.loginSameTime("anna", "wrong")).isFalse();
        assertThat(TimingLeak.login("bert", "correct horse")).isFalse();
        // also not with the password behind the stand-in hash
        assertThat(TimingLeak.loginSameTime("bert", "a password that nobody has")).isFalse();
    }

    @Test
    void onlyTheQuickLoginTellsByItsTimeThatTheUserIsUnknown() {
        double quick = TimingLeak.millis(() -> TimingLeak.login("bert", "wrong"));
        double same = TimingLeak.millis(() -> TimingLeak.loginSameTime("bert", "wrong"));
        double known = TimingLeak.millis(() -> TimingLeak.loginSameTime("anna", "wrong"));

        assertThat(quick).isLessThan(known / 10);
        assertThat(same).isBetween(known / 3, known * 3);
    }
}
