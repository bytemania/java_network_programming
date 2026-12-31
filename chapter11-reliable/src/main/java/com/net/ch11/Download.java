package com.net.ch11;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.InetAddress;
import java.net.ProtocolException;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

/** Fetches one megabyte over connections that break. */
public class Download {

    static final int SIZE = 1_000_000;
    static final int LIMIT = 10_000_000;             // no larger file, please

    static void main() throws IOException {
        run("from the start", false, false);
        run("continue", true, false);
        run("continue, file changes", true, true);
    }

    /** Tries up to 20 times, continuing or not; the file may change after the second try. */
    static void run(String name, boolean resume, boolean change) throws IOException {
        Random random = new Random(3);
        byte[] first = new byte[SIZE];
        random.nextBytes(first);
        Path part = Files.createTempFile("download", ".part");
        try (FileDesk desk = new FileDesk(first, () -> random.nextInt(600_000))) {
            byte[] hash = new byte[FileDesk.HASH];
            int tries = 0;
            boolean done = false;
            while (!done && tries < 20) {
                if (!resume) {
                    Files.write(part, new byte[0]);
                }
                try {
                    done = fetch(desk.listener.getLocalPort(), part, hash);
                } catch (IOException e) {
                    // for example a reset: keep what we have, and come again
                }
                if (++tries == 2 && change) {
                    desk.file = Arrays.copyOf(first, SIZE - 1);  // new
                }
            }
            boolean right = Arrays.equals(Files.readAllBytes(part), desk.file);
            IO.println("%-23s %2d tries, %9d bytes sent, file is right: %b".formatted(
                    name, tries, desk.sent.get(), right));
        } finally {
            Files.delete(part);
        }
    }

    /** One try. Keeps what has arrived, and says whether the file is complete. */
    static boolean fetch(int port, Path part, byte[] hash) throws IOException {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port);
                RandomAccessFile file = new RandomAccessFile(part.toFile(), "rw")) {
            s.setSoTimeout(5_000);
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            out.write(hash);
            out.writeLong(file.length());
            DataInputStream in = new DataInputStream(s.getInputStream());
            byte[] now = new byte[FileDesk.HASH];
            in.readFully(now);                       // which file is it now?
            long size = in.readLong();
            long offset = in.readLong();
            long mine = Arrays.equals(now, hash) ? file.length() : 0;
            if (offset < 0 || offset > mine || offset > size || size > LIMIT) {
                throw new ProtocolException(size + " bytes, from " + offset);
            }
            file.setLength(offset);                  // 0 if it is another file
            file.seek(offset);
            System.arraycopy(now, 0, hash, 0, hash.length);
            byte[] buffer = new byte[8_192];
            long left = size - offset;
            while (left > 0) {
                int n = in.read(buffer, 0, (int) Math.min(buffer.length, left));
                if (n < 0) {
                    return false;                    // broken: come again
                }
                file.write(buffer, 0, n);
                left -= n;
            }
        }
        if (!Arrays.equals(FileDesk.sha256(Files.readAllBytes(part)), hash)) {
            Files.write(part, new byte[0]);          // damaged: start again
            return false;
        }
        return true;
    }
}
