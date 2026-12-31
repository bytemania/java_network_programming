package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Timeout(30)
class FileSenderTest {

    @TempDir
    Path folder;

    @ParameterizedTest
    @ValueSource(ints = {0, 1, Channel.MAX, Channel.MAX + 1, 100_000})
    void sendsTheSizeThePiecesTheHashAndTheEnd(int size) throws Exception {
        byte[] content = new byte[size];
        new Random(1).nextBytes(content);
        Path file = Files.write(folder.resolve("file"), content);

        List<byte[]> messages = sent(file);

        assertThat(ByteBuffer.wrap(messages.getFirst()).getLong()).isEqualTo(size);
        var pieces = messages.subList(1, messages.size() - 1);
        assertThat(pieces).hasSize((size + Channel.MAX - 1) / Channel.MAX);
        var joined = new ByteArrayOutputStream();
        pieces.forEach(joined::writeBytes);
        assertThat(joined.toByteArray()).isEqualTo(content);
        assertThat(messages.getLast()).isEqualTo(
                MessageDigest.getInstance("SHA3-256").digest(content));
    }

    /** All messages up to the end, read through a second channel. */
    private static List<byte[]> sent(Path file) throws Exception {
        byte[] secret = new byte[44];
        try (ServerSocket listener = new ServerSocket(0, 1,
                        InetAddress.getLoopbackAddress());
                Socket near = new Socket(InetAddress.getLoopbackAddress(),
                        listener.getLocalPort());
                Socket far = listener.accept()) {
            far.setSoTimeout(5_000);
            Channel sender = new Channel(near, new DataInputStream(near.getInputStream()),
                    new FrameCipher(secret), new FrameCipher(secret));
            Channel receiver = new Channel(far, new DataInputStream(far.getInputStream()),
                    new FrameCipher(secret), new FrameCipher(secret));
            Thread sending = Thread.ofVirtual().start(() -> {
                try {
                    FileSender.send(sender, file);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            List<byte[]> messages = new ArrayList<>();
            for (byte[] m = receiver.receive(); m != null; m = receiver.receive()) {
                messages.add(m);
            }
            sending.join();
            return messages;
        }
    }
}
