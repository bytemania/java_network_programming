package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PartialReadsTest {

    @Test
    void oneMegabyteWriteArrivesInSeveralReadsThatAddUpToIt() throws Exception {
        List<String> log = new ArrayList<>();

        PartialReads.Findings f = PartialReads.run(50, log::add);

        assertThat(f.sizes().stream().mapToLong(Integer::longValue).sum()).isEqualTo(1 << 20);
        assertThat(f.sizes()).hasSizeGreaterThanOrEqualTo(4);   // a 256 KiB buffer, 1 MiB
        assertThat(f.sizes()).allMatch(n -> n > 0 && n <= 256 * 1024);
        assertThat(log.getFirst()).isEqualTo(
                "1 MiB in one write took " + f.sizes().size() + " reads of:");
    }

    @Test
    void aHeaderInTwoPiecesIsNotCompleteAfterOneRead() throws Exception {
        PartialReads.Findings f = PartialReads.run(150, s -> { });

        assertThat(f.firstRead()).isBetween(1, 10);
        assertThat(f.firstRead() + f.rest()).isEqualTo(10);   // readNBytes brought the rest
        assertThat(f.available()).isLessThanOrEqualTo(10);
    }

    @Test
    void readFullyReturnsAfterAllBytesAndFailsWithEofWhenTheStreamEndsFirst()
            throws Exception {
        List<String> log = new ArrayList<>();

        PartialReads.Findings f = PartialReads.run(50, log::add);

        assertThat(log).contains("readFully(byte[10]) returned all 10 bytes");
        assertThat(f.eof()).isInstanceOf(EOFException.class);
        assertThat(log.getLast()).isEqualTo("readFully with 3 bytes and a FIN: java.io.EOFException");
    }

    @Test
    void readFullyAndReadNBytesBehaveAsTheBookSaysOnAShortStream() throws Exception {
        byte[] three = {1, 2, 3};

        assertThat(new ByteArrayInputStream(three).readNBytes(10)).hasSize(3);
        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                new DataInputStream(new ByteArrayInputStream(three)).readFully(new byte[10]))
                .isInstanceOf(EOFException.class);
    }

    @Test
    void readNBytesAllocatesAsTheBytesArriveNotTheRequestedSize() throws Exception {
        // asking for 1 GiB of a 40-byte stream must not allocate 1 GiB
        byte[] result = new ByteArrayInputStream(new byte[40]).readNBytes(1 << 30);

        assertThat(result).hasSize(40);
    }
}
