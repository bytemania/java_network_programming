package com.net.ch12;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import org.bouncycastle.crypto.digests.SHA3Digest;

/** The size, the pieces, the SHA3-256 of the whole file, and the end. */
final class FileSender {

    private FileSender() {
    }

    /** Reads the file once, piece by piece, and hashes what it sends. */
    static void send(Channel channel, Path file)
            throws IOException, GeneralSecurityException {
        SHA3Digest sha = new SHA3Digest(256);
        channel.send(ByteBuffer.allocate(8).putLong(Files.size(file)).array());
        try (InputStream in = Files.newInputStream(file)) {
            byte[] piece = in.readNBytes(Channel.MAX);
            while (piece.length > 0) {
                sha.update(piece, 0, piece.length);
                channel.send(piece);
                piece = in.readNBytes(Channel.MAX);
            }
        }
        byte[] hash = new byte[32];
        sha.doFinal(hash, 0);
        channel.send(hash);
        channel.end();
    }
}
