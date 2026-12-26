package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.bouncycastle.asn1.DEROctetString;
import org.junit.jupiter.api.Test;

class DerFramingTest {

    private final List<String> lines = new ArrayList<>();

    @Test
    void theHeaderGrowsWithTheLength() throws Exception {
        DerFraming.Findings f = DerFraming.run(lines::add);

        assertThat(f.headers()).containsExactly("0405", "0481c8", "0483011170");
        assertThat(lines.getFirst()).isEqualTo("OCTET STRING of      5 bytes: header 0405");
        assertThat(lines).contains("OCTET STRING of 70,000 bytes: header 0483011170");
    }

    @Test
    void framesWrittenToASocketAreReadBackWithTheirSizes() throws Exception {
        DerFraming.Findings f = DerFraming.run(lines::add);
        assertThat(f.received()).containsExactly(5, 200, 70_000);
        assertThat(lines).contains("read from the socket: OCTET STRING of 200 bytes");
    }

    @Test
    void theLimitRejectsAHugeLengthBeforeReadingTheContent() throws Exception {
        DerFraming.Findings f = DerFraming.run(lines::add);

        DerFraming.Hostile huge = f.hostile().get(0);
        assertThat(huge.header()).isEqualTo("04847fffffff");
        assertThat(huge.limited())
                .isEqualTo("corrupted stream - out of bounds length found: 2147483647 > 1048576");
        // the default limit is the maximum heap of the JVM
        long defaultLimit = Math.min(Runtime.getRuntime().maxMemory(), Integer.MAX_VALUE);
        assertThat(huge.byDefault()).contains("out of bounds length found: 2147483647 > "
                + defaultLimit);
    }

    @Test
    void aHundredMebibyteHeaderIsRefusedByTheLimitAndNeverAllocated() throws Exception {
        DerFraming.Hostile h = DerFraming.run(lines::add).hostile().get(1);

        assertThat(h.limited())
                .isEqualTo("corrupted stream - out of bounds length found: 104857600 > 1048576");
        // with the default limit it passes the check, but BC allocates as bytes arrive
        assertThat(h.byDefault()).contains("object truncated")
                .doesNotContain("MiB allocated");
    }

    @Test
    void berIsAcceptedAndReEncodedAsDer() throws Exception {
        DerFraming.Hostile h = DerFraming.run(lines::add).hostile().get(2);

        assertThat(h.header()).isEqualTo("04810548656c6c6f");   // 04 81 05: not minimal
        assertThat(h.limited()).isEqualTo("accepted 5 bytes, DER re-encoding 040548656c6c6f");
        assertThat(h.byDefault()).isEqualTo(h.limited());
    }

    @Test
    void malformedLengthsAreRefusedWithOrWithoutALimit() throws Exception {
        DerFraming.Findings f = DerFraming.run(lines::add);

        DerFraming.Hostile indefinite = f.hostile().get(3);
        assertThat(indefinite.limited()).isEqualTo(
                "indefinite-length primitive encoding encountered");
        assertThat(indefinite.byDefault()).isEqualTo(indefinite.limited());

        DerFraming.Hostile reserved = f.hostile().get(4);
        assertThat(reserved.limited()).isEqualTo("invalid long form definite-length 0xFF");
        assertThat(reserved.byDefault()).isEqualTo(reserved.limited());
    }

    @Test
    void aBodyThatEndsWithTheStreamIsCopiedOnlyUpToTheLimit() {
        assertThat(DerFraming.pipeAllLimited(2 << 20, DerFraming.LIMIT))
                .isEqualTo("StreamOverflowException: Data Overflow");
        assertThat(DerFraming.pipeAllLimited(1 << 19, DerFraming.LIMIT)).isEqualTo("copied");
    }

    @Test
    void theEncodingIsDerSoEveryValueHasOneForm() throws Exception {
        // the long form with the minimum number of length bytes
        assertThat(new DEROctetString(new byte[127]).getEncoded()).startsWith(0x04, 0x7f);
        assertThat(new DEROctetString(new byte[128]).getEncoded()).startsWith(0x04, 0x81, 0x80);
    }
}
