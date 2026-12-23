package com.net.ch3;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.Security;
import java.util.Random;
import javax.crypto.Mac;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.Test;

class SynCookiesTest {

    private static final int SERVER = 0xc6336414, CLIENT = 0xc000020a;
    private static final int X = 0x1f3a2b4c;
    private static final int NOW = 29_000_000;           // some minute counter

    private final SynCookies s = new SynCookies(new Random(42));   // fixed keys

    @Test
    void sipHashMatchesTheReferenceTestVector() {
        assertThat(SynCookies.vector()).isEqualTo(SynCookies.VECTOR);
    }

    @Test
    void bouncyCastleRegistersSipHashForTheJcaButTheJdkDoesNot() throws Exception {
        assertThat(Security.getProvider("BC")).isNull();
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> Mac.getInstance("SipHash-2-4"))
                .isInstanceOf(java.security.NoSuchAlgorithmException.class);
        assertThat(Mac.getInstance("SipHash-2-4", new BouncyCastleProvider())
                .getAlgorithm()).isEqualTo("SipHash-2-4");
    }

    @Test
    void isnDependsOnTheFourTupleAndGrowsWithTheClock() {
        long t = 1_000_000;
        int a = s.isn(SERVER, 7070, CLIENT, 49194, t);

        assertThat(s.isn(SERVER, 7070, CLIENT, 49195, t)).isNotEqualTo(a);
        assertThat(s.isn(SERVER, 7070, CLIENT, 49194, t)).isEqualTo(a);   // repeatable
        assertThat(s.isn(SERVER, 7070, CLIENT, 49194, t + 250) - a).isEqualTo(250);
    }

    @Test
    void differentKeysGiveDifferentIsns() {
        SynCookies other = new SynCookies(new Random(43));

        assertThat(other.isn(SERVER, 7070, CLIENT, 49194, 0))
                .isNotEqualTo(s.isn(SERVER, 7070, CLIENT, 49194, 0));
    }

    @Test
    void cookieIsAcceptedInItsMinuteAndTheNextThenRejected() {
        int cookie = s.cookie(CLIENT, 49194, SERVER, 7070, X, 1460, NOW);

        assertThat(s.check(cookie, CLIENT, 49194, SERVER, 7070, X, NOW)).isEqualTo(1460);
        assertThat(s.check(cookie, CLIENT, 49194, SERVER, 7070, X, NOW + 1)).isEqualTo(1460);
        assertThat(s.check(cookie, CLIENT, 49194, SERVER, 7070, X, NOW + 2)).isZero();
        assertThat(s.check(cookie, CLIENT, 49194, SERVER, 7070, X, NOW + 100)).isZero();
    }

    @Test
    void cookieIsBoundToTheFourTupleAndTheClientIsn() {
        int cookie = s.cookie(CLIENT, 49194, SERVER, 7070, X, 1460, NOW);

        assertThat(s.check(cookie, CLIENT, 49195, SERVER, 7070, X, NOW)).isZero();
        assertThat(s.check(cookie, CLIENT, 49194, SERVER, 7071, X, NOW)).isZero();
        assertThat(s.check(cookie, CLIENT + 1, 49194, SERVER, 7070, X, NOW)).isZero();
        assertThat(s.check(cookie, CLIENT, 49194, SERVER, 7070, X + 0x1000, NOW)).isZero();
    }

    @Test
    void mssIsRoundedDownToATableEntry() {
        assertThat(mssOf(1460)).isEqualTo(1460);
        assertThat(mssOf(1500)).isEqualTo(1460);
        assertThat(mssOf(1440)).isEqualTo(1440);
        assertThat(mssOf(1400)).isEqualTo(1300);
        assertThat(mssOf(1000)).isEqualTo(536);
        assertThat(mssOf(100)).isEqualTo(536);               // below the table: the smallest
    }

    @Test
    void randomAcknowledgmentsAreNotAccepted() {
        int accepted = SynCookies.blindGuesses(s, new Random(7), 200_000, CLIENT, 49194,
                SERVER, 7070, X, NOW);

        assertThat(accepted).isZero();
    }

    private int mssOf(int announced) {
        int cookie = s.cookie(CLIENT, 49194, SERVER, 7070, X, announced, NOW);
        return s.check(cookie, CLIENT, 49194, SERVER, 7070, X, NOW);
    }
}
