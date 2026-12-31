package com.net.ch12;

import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ProtocolException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import org.bouncycastle.crypto.digests.SHA3Digest;
import org.bouncycastle.util.Arrays;

/** The file gets its real name only when everything has arrived and is right. */
final class FileReceiver {

    private FileReceiver() {
    }

    /** Writes to file + ".part" and renames it only when size, hash and end are right. */
    static void receive(Channel channel, Path file, long limit)
            throws IOException, GeneralSecurityException {
        long size = ByteBuffer.wrap(next(channel)).getLong();
        if (size < 0 || size > limit) {
            throw new ProtocolException("a file of " + size + " bytes");
        }
        Path part = Path.of(file + ".part");
        SHA3Digest sha = new SHA3Digest(256);
        try (OutputStream out = Files.newOutputStream(part)) {
            long left = size;
            while (left > 0) {
                byte[] piece = next(channel);
                left -= piece.length;
                if (left < 0) {
                    throw new ProtocolException("more than the announced size");
                }
                sha.update(piece, 0, piece.length);
                out.write(piece);
            }
        }
        byte[] hash = new byte[32];
        sha.doFinal(hash, 0);
        if (!Arrays.constantTimeAreEqual(hash, next(channel))
                || channel.receive() != null) {
            throw new ProtocolException("this is not the file that was sent");
        }
        Files.move(part, file, StandardCopyOption.ATOMIC_MOVE);
    }

    /** A message that must come: the sender may not end here. */
    private static byte[] next(Channel channel)
            throws IOException, GeneralSecurityException {
        byte[] message = channel.receive();
        if (message == null) {
            throw new EOFException("ended too early");
        }
        return message;
    }
}
