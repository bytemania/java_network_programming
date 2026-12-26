package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SelectorKeysTest {

    private final List<String> lines = new ArrayList<>();

    @Test
    void readinessIsALevelNotAnEvent() throws Exception {
        SelectorKeys.Findings f = SelectorKeys.run(lines::add);

        assertThat(f.step("nothing sent").returned()).isZero();
        assertThat(f.step("nothing sent").ready()).isEqualTo("-");
        assertThat(f.step("6 bytes sent").returned()).isEqualTo(1);
        assertThat(f.step("6 bytes sent").ready()).isEqualTo("R");
        // 4 of 6 bytes read: the channel is reported again although nothing new arrived
        assertThat(f.step("4 of 6 bytes read").returned()).isEqualTo(1);
        assertThat(f.step("4 of 6 bytes read").ready()).isEqualTo("R");
        // everything read: nothing selected, but readyOps is stale
        assertThat(f.step("all bytes read").returned()).isZero();
        assertThat(f.step("all bytes read").selectedKeys()).isZero();
        assertThat(f.step("all bytes read").ready()).isEqualTo("R");
    }

    @Test
    void aKeyThatIsNotRemovedIsNotUpdatedAgain() throws Exception {
        SelectorKeys.Findings f = SelectorKeys.run(lines::add);

        SelectorKeys.Step notRemoved = f.step("again, key not removed");
        assertThat(notRemoved.returned()).isZero();
        assertThat(notRemoved.selectedKeys()).isEqualTo(1);
        assertThat(f.repeatedSelectMillis()).isLessThan(500);   // returned at once, not after 1 s
        assertThat(f.step("again, key removed").returned()).isEqualTo(1);
    }

    @Test
    void writeIsReadyAtOnceAndWakeupIsRemembered() throws Exception {
        SelectorKeys.Findings f = SelectorKeys.run(lines::add);

        assertThat(f.step("OP_WRITE added").returned()).isEqualTo(1);
        assertThat(f.step("OP_WRITE added").ready()).isEqualTo("W");
        assertThat(f.step("wakeup from a thread").returned()).isZero();
        assertThat(f.step("wakeup before select").returned()).isZero();
    }

    @Test
    void aCancelledKeyStaysInTheKeySetUntilTheNextSelect() throws Exception {
        SelectorKeys.Findings f = SelectorKeys.run(lines::add);

        assertThat(f.validAfterCancel()).isFalse();
        assertThat(f.keysAfterCancel()).isEqualTo(1);
        assertThat(f.validAfterSelect()).isFalse();
        assertThat(f.keysAfterSelect()).isZero();
    }

    @Test
    void openingASelectorCostsKernelDescriptors() throws Exception {
        SelectorKeys.Findings f = SelectorKeys.run(lines::add);
        assumeTrue(f.before().available(), "lsof is not installed");

        assertThat(f.after().queues()).isGreaterThan(f.before().queues());
        assertThat(f.after().pipes()).isGreaterThan(f.before().pipes());
        assertThat(f.selector()).contains("Selector");
    }
}
