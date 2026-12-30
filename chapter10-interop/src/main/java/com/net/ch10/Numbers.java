package com.net.ch10;

import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.Instant;

/** The same bytes, read with different ideas of what they are. */
public class Numbers {

    static void main() {
        ByteBuffer wire = ByteBuffer.wrap(new byte[] {-1, -1, -1, 56});
        int asInt = wire.getInt(0);
        IO.println("ff ff ff 38 is");
        IO.println("  signed int       " + asInt);
        IO.println("  unsigned int     " + Integer.toUnsignedLong(asInt));
        IO.println("  little-endian    "
                + wire.duplicate().order(ByteOrder.LITTLE_ENDIAN).getInt(0));
        IO.println("  float            " + wire.getFloat(0));

        byte b = (byte) 200;
        IO.println("one byte c8:       " + b + " or " + (b & 0xff));

        long id = 9_007_199_254_740_993L;                     // 2 to the 53, plus 1
        IO.println("id as a long       " + id);
        IO.println("id as a double     " + (long) (double) id);

        IO.println("ten cents + twenty " + (0.10 + 0.20));
        IO.println("BigDecimal         "
                + new BigDecimal("0.10").add(new BigDecimal("0.20")));

        long now = 1_800_000_000L;                            // seconds since 1970
        IO.println("as seconds         " + Instant.ofEpochSecond(now));
        IO.println("as milliseconds    " + Instant.ofEpochMilli(now));
        IO.println("largest signed int " + Instant.ofEpochSecond(
                Integer.MAX_VALUE));
    }
}
