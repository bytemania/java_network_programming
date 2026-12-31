package com.net.ch11;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.ReadableByteChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.CRC32;

/** A file with one record for each payment: number (8), cents (4), CRC (4). */
class Journal implements AutoCloseable {

    static final int RECORD = 16;

    private final FileChannel file;

    Journal(Path path) throws IOException {
        file = FileChannel.open(path, StandardOpenOption.CREATE,
                StandardOpenOption.READ, StandardOpenOption.WRITE);
    }

    /**
     * Reads the good records, and cuts off a torn end. A damaged record with a good one behind
     * it is something else: nothing is cut, and the journal is refused.
     */
    Map<Long, Integer> readAll() throws IOException {
        Map<Long, Integer> payments = new LinkedHashMap<>();
        ByteBuffer b = ByteBuffer.allocate(RECORD);
        long good = 0;
        file.position(0);
        while (fill(file, b.clear())) {
            if (!intact(b)) {
                if (intactRecordFollows(b)) {
                    throw new IOException("damaged record at byte " + good);
                }
                break;
            }
            payments.put(b.getLong(0), b.getInt(8));
            good += RECORD;
        }
        file.truncate(good);
        file.position(good);
        return payments;
    }

    private boolean intactRecordFollows(ByteBuffer b) throws IOException {
        while (fill(file, b.clear())) {
            if (intact(b)) {
                return true;
            }
        }
        return false;
    }

    private static boolean intact(ByteBuffer b) {
        return b.getInt(12) == crc(b);
    }

    /** A read may give fewer bytes than asked: false only if the file ends first. */
    static boolean fill(ReadableByteChannel in, ByteBuffer b) throws IOException {
        while (b.hasRemaining()) {
            if (in.read(b) < 0) {
                return false;
            }
        }
        return true;
    }

    /** When this method returns, the record is on the disk. */
    void append(long number, int cents) throws IOException {
        ByteBuffer b = record(number, cents);
        while (b.hasRemaining()) {
            file.write(b);
        }
        file.force(false);
    }

    /** The 16 bytes of one payment, ready to be written. */
    static ByteBuffer record(long number, int cents) {
        ByteBuffer b = ByteBuffer.allocate(RECORD).putLong(number).putInt(cents);
        return b.putInt(crc(b)).flip();
    }

    private static int crc(ByteBuffer b) {
        CRC32 crc = new CRC32();
        crc.update(b.array(), 0, 12);
        return (int) crc.getValue();
    }

    @Override
    public void close() throws IOException {
        file.close();
    }
}
