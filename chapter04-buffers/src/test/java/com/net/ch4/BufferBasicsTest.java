package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BufferBasicsTest {

    private final List<String> lines = new ArrayList<>();

    @Test
    void theThreeIndexesFollowEachStep() throws Exception {
        BufferBasics.Findings f = BufferBasics.run(lines::add);

        assertThat(f.steps()).containsExactly(
                new BufferBasics.Step("allocate(16)", 0, 16, 16, 16),
                new BufferBasics.Step("put 5 bytes", 5, 16, 16, 11),
                new BufferBasics.Step("flip", 0, 5, 16, 5),
                new BufferBasics.Step("get 3 bytes", 3, 5, 16, 2),
                new BufferBasics.Step("compact", 2, 16, 16, 14),
                new BufferBasics.Step("clear", 0, 16, 16, 16));
        assertThat(lines.getFirst())
                .isEqualTo("allocate(16)  position  0  limit 16  capacity 16  remaining 16");
    }

    @Test
    void compactAndClearLeaveTheOldBytesInPlace() {
        ByteBuffer b = ByteBuffer.allocate(16).put("HELLO".getBytes()).flip();
        b.get(new byte[3]);
        b.compact();
        // "LO" moved to the start; the old L L O are still in cells 2 to 4 until overwritten
        assertThat(b.array()).startsWith('L', 'O', 'L', 'L', 'O');
        b.clear();
        assertThat(b.array()).startsWith('L', 'O', 'L', 'L', 'O');
    }

    @Test
    void aBufferIsBigEndianByDefaultWhateverTheProcessor() throws Exception {
        BufferBasics.Findings f = BufferBasics.run(lines::add);

        assertThat(f.bigEndian()).isEqualTo("00000001");
        assertThat(f.littleEndian()).isEqualTo("01000000");
        assertThat(f.defaultOrder()).isEqualTo(ByteOrder.BIG_ENDIAN);
        assertThat(f.nativeOrder()).isEqualTo(ByteOrder.nativeOrder());
        assertThat(lines).contains("putInt(1) big-endian:    00000001",
                "putInt(1) little-endian: 01000000");
    }

    @Test
    void aDirectBufferIsCountedButTheHiddenTemporaryBufferIsNot() throws Exception {
        BufferBasics.Findings f = BufferBasics.run(lines::add);

        BufferBasics.Pool start = f.pools().get(0);
        BufferBasics.Pool direct = f.pools().get(1);
        BufferBasics.Pool afterHeap = f.pools().get(2);
        assertThat(f.pools()).extracting(BufferBasics.Pool::when).containsExactly(
                "at start", "after allocateDirect(1 MiB)",
                "after writing a 4 MiB heap buffer");
        assertThat(direct.bytes() - start.bytes()).isGreaterThanOrEqualTo(1 << 20);
        assertThat(direct.count()).isGreaterThan(start.count());
        // writing 4 MiB from the heap made a 4 MiB temporary buffer that the MXBean never sees
        assertThat(afterHeap.bytes()).isLessThan(direct.bytes() + (1 << 20));
    }

    @Test
    void nativeMemoryIsReportedOnlyWhenTrackingIsOn() throws Exception {
        BufferBasics.Findings f = BufferBasics.run(lines::add);
        for (BufferBasics.Pool p : f.pools()) {
            if (p.nativeOther() != null) {
                assertThat(p.nativeOther()).startsWith("Other (reserved=");
            }
        }
        long tracked = f.pools().stream().filter(p -> p.nativeOther() != null).count();
        assertThat(tracked).isIn(0L, 3L);                    // all three lines, or none
    }
}
