package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ProtocolException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(30)
class FileReceiverTest {

    private static final byte[] CONTENT = {1, 2, 3, 4, 5};

    @TempDir
    Path folder;

    private interface Sender {
        void send(Channel channel) throws Exception;
    }

    /** Runs the receiver against a sender that does what the test wants. */
    private void receive(Sender sender, long limit) throws Exception {
        byte[] secret = new byte[44];
        Thread sending = null;
        try (ServerSocket listener = new ServerSocket(0, 1,
                        InetAddress.getLoopbackAddress());
                Socket near = new Socket(InetAddress.getLoopbackAddress(),
                        listener.getLocalPort());
                Socket far = listener.accept()) {
            far.setSoTimeout(5_000);
            sending = Thread.ofVirtual().start(() -> {
                try (near) {                             // closing ends the line
                    sender.send(new Channel(near, new DataInputStream(near.getInputStream()),
                            new FrameCipher(secret), new FrameCipher(secret)));
                } catch (Exception e) {
                    // the receiver gave up
                }
            });
            FileReceiver.receive(new Channel(far,
                    new DataInputStream(far.getInputStream()), new FrameCipher(secret),
                    new FrameCipher(secret)), folder.resolve("file"), limit);
        } finally {
            if (sending != null) {
                sending.join();                          // after the sockets are closed
            }
        }
    }

    private static byte[] size(long size) {
        return ByteBuffer.allocate(8).putLong(size).array();
    }

    private static byte[] hash(byte[] content) throws Exception {
        return MessageDigest.getInstance("SHA3-256").digest(content);
    }

    @Test
    void getsWhatFileSenderSends() throws Exception {
        byte[] content = new byte[100_000];
        new Random(2).nextBytes(content);
        Path source = Files.write(folder.resolve("source"), content);

        receive(channel -> FileSender.send(channel, source), content.length);

        assertThat(folder.resolve("file")).hasBinaryContent(content);
        assertThat(folder.resolve("file.part")).doesNotExist();
    }

    @Test
    void refusesASizeOverTheLimitBeforeItCreatesAnything() {
        for (long size : new long[] {11, -1}) {
            assertThatThrownBy(() -> receive(channel -> channel.send(size(size)), 10))
                    .isInstanceOf(ProtocolException.class)
                    .hasMessage("a file of " + size + " bytes");
        }
        assertThat(folder).isEmptyDirectory();
    }

    @Test
    void refusesMoreThanTheAnnouncedSize() {
        assertThatThrownBy(() -> receive(channel -> {
            channel.send(size(4));
            channel.send(CONTENT);
        }, 100)).hasMessage("a piece of 5 bytes, but 4 are missing");

        assertThat(folder.resolve("file")).doesNotExist();
    }

    @Test
    void refusesABadSizeHeaderAndAnEmptyPiece() {
        assertThatThrownBy(() -> receive(channel -> channel.send(new byte[3]), 100))
                .isInstanceOf(ProtocolException.class).hasMessage("this is not a size");
        assertThatThrownBy(() -> receive(channel -> {
            channel.send(size(4));
            channel.send(new byte[0]);
        }, 100)).hasMessage("a piece of 0 bytes, but 4 are missing");
    }

    @Test
    void aWrongHashOrAMissingEndGivesNoFile() {
        assertThatThrownBy(() -> receive(channel -> {
            channel.send(size(5));
            channel.send(CONTENT);
            channel.send(new byte[32]);
            channel.end();
        }, 100)).hasMessage("this is not the file that was sent");

        assertThatThrownBy(() -> receive(channel -> {       // cut after the hash
            channel.send(size(5));
            channel.send(CONTENT);
            channel.send(hash(CONTENT));
        }, 100)).isInstanceOf(EOFException.class);

        assertThat(folder.resolve("file")).doesNotExist();
        assertThat(folder.resolve("file.part")).hasBinaryContent(CONTENT);
    }

    @Test
    void anEndInTheMiddleIsTooEarly() throws IOException {
        assertThatThrownBy(() -> receive(channel -> {
            channel.send(size(10));
            channel.send(CONTENT);
            channel.end();
        }, 100)).isInstanceOf(EOFException.class).hasMessage("ended too early");

        assertThat(Files.size(folder.resolve("file.part"))).isEqualTo(5);
        assertThat(folder.resolve("file")).doesNotExist();
    }
}
