package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ByteOrdersTest {

    private final List<String> lines = new ArrayList<>();

    @Test
    void theSameNumbersHaveMirroredBytes() throws Exception {
        ByteOrders.Findings f = ByteOrders.run(lines::add);

        assertThat(f.layouts()).containsExactly(
                new ByteOrders.Layout(ByteOrder.BIG_ENDIAN,
                        "0a 0b 0c 0d", "01 bb", "00 00 00 00 00 00 00 01"),
                new ByteOrders.Layout(ByteOrder.LITTLE_ENDIAN,
                        "0d 0c 0b 0a", "bb 01", "01 00 00 00 00 00 00 00"));
        assertThat(f.nativeOrder()).isEqualTo(ByteOrder.nativeOrder());
        assertThat(lines.getFirst()).isEqualTo("this processor: " + ByteOrder.nativeOrder());
    }

    @Test
    void aLittleEndianLengthReadAsBigEndianIsAValidButWrongNumber() throws Exception {
        ByteOrders.Findings f = ByteOrders.run(lines::add);

        assertThat(f.disagreements()).containsExactly(
                new ByteOrders.Disagreement(5, "05 00 00 00", 83_886_080, 5),
                new ByteOrders.Disagreement(200, "c8 00 00 00", -939_524_096, 200),
                new ByteOrders.Disagreement(0x01000001, "01 00 00 01",
                        0x01000001, 0x01000001));
        assertThat(lines).contains(
                "sent 5, wire 05 00 00 00, read as big 83886080, as little 5");
    }

    @Test
    void symmetricValuesHideTheError() {
        // 0 and 01 00 00 01 are the same number in both orders: a poor test value
        ByteBuffer b = ByteBuffer.allocate(4).putInt(0x01000001);
        assertThat(b.order(ByteOrder.LITTLE_ENDIAN).getInt(0)).isEqualTo(0x01000001);
        // 0x0A0B0C0D has four different bytes, so it shows the difference
        ByteBuffer fresh = ByteBuffer.allocate(4).putInt(0x0A0B0C0D);   // order() mutates, so start anew
        assertThat(fresh.order(ByteOrder.LITTLE_ENDIAN).getInt(0)).isNotEqualTo(0x0A0B0C0D);
    }

    @Test
    void theOrderBelongsToTheBufferObject() throws Exception {
        ByteOrders.Derived d = ByteOrders.run(lines::add).derived();

        assertThat(d.buffer()).isEqualTo(5);
        assertThat(d.duplicate()).isEqualTo(83_886_080);     // big-endian again
        assertThat(d.slice()).isEqualTo(83_886_080);
        assertThat(d.readOnly()).isEqualTo(83_886_080);
        assertThat(d.intView()).isEqualTo(5);                // views keep the order
    }

    @Test
    void setTheOrderAgainAfterDuplicate() {
        ByteBuffer little = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        little.putInt(0, 5);
        ByteBuffer copy = little.duplicate().order(little.order());
        assertThat(copy.getInt(0)).isEqualTo(5);
    }

    @Test
    void conversionsWithoutAByteBuffer() throws Exception {
        ByteOrders.Other o = ByteOrders.run(lines::add).other();

        assertThat(o.packLittle()).isEqualTo("0d 0c 0b 0a");
        assertThat(o.reversed()).isEqualTo(83_886_080);
        assertThat(o.utf8()).isEqualTo("68 65 6c 6c 6f");
        assertThat(Integer.reverseBytes(o.reversed())).isEqualTo(5);
    }
}
