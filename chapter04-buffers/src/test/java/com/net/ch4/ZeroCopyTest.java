package com.net.ch4;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ZeroCopyTest {

    @TempDir
    Path dir;

    /** Sends the file with the given method and returns the bytes the receiver got. */
    private static byte[] transfer(Path file, ZeroCopy.Sender sender) throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(loopback, 0));
                SocketChannel out = SocketChannel.open(listener.getLocalAddress());
                SocketChannel in = listener.accept()) {
            ByteArrayOutputStream received = new ByteArrayOutputStream();
            Thread reader = Thread.ofPlatform().start(() -> {
                ByteBuffer buf = ByteBuffer.allocate(64 * 1024);
                try {
                    while (in.read(buf.clear()) >= 0) {
                        received.write(buf.array(), 0, buf.position());
                    }
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
            sender.send(file, out);
            out.shutdownOutput();
            reader.join();
            return received.toByteArray();
        }
    }

    private static ZeroCopy.Sender stream(int size) {
        return (file, out) -> ZeroCopy.streamCopy(file, out, size);
    }

    private Path randomFile(int size) throws IOException {
        byte[] data = new byte[size];
        new Random(1).nextBytes(data);
        return Files.write(dir.resolve("data.bin"), data);
    }

    @Test
    void allMethodsDeliverTheFileByteForByte() throws Exception {
        Path file = randomFile(3 * (1 << 20) + 12_345);             // not a multiple of any buffer
        byte[] expected = Files.readAllBytes(file);

        assertThat(transfer(file, stream(8 * 1024))).isEqualTo(expected);
        assertThat(transfer(file, stream(64 * 1024))).isEqualTo(expected);
        assertThat(transfer(file, ZeroCopy::channelCopy)).isEqualTo(expected);
        assertThat(transfer(file, ZeroCopy::transferTo)).isEqualTo(expected);
    }

    @Test
    void anEmptyFileSendsNothingAndEndsTheStream() throws Exception {
        Path empty = Files.write(dir.resolve("empty.bin"), new byte[0]);

        assertThat(transfer(empty, stream(8 * 1024))).isEmpty();
        assertThat(transfer(empty, ZeroCopy::channelCopy)).isEmpty();
        assertThat(transfer(empty, ZeroCopy::transferTo)).isEmpty();
    }

    @Test
    void createFileWritesTheRequestedSize() throws Exception {
        Path file = dir.resolve("zeros.bin");

        ZeroCopy.createFile(file, 5L << 20);

        assertThat(Files.size(file)).isEqualTo(5L << 20);
    }

    @Test
    void measureReportsTheMedianOfTheRunsAndChecksTheByteCount() throws Exception {
        Path file = dir.resolve("m.bin");
        ZeroCopy.createFile(file, 8L << 20);

        ZeroCopy.Result r = ZeroCopy.measure("FileChannel.transferTo", file,
                ZeroCopy::transferTo, 3);

        assertThat(r.name()).isEqualTo("FileChannel.transferTo");
        assertThat(r.wallMs()).isPositive();
        assertThat(r.mibPerSecond()).isPositive();
        assertThat(r.cpuMs()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void aSenderThatSendsTooLittleIsReported() throws Exception {
        Path file = dir.resolve("short.bin");
        ZeroCopy.createFile(file, 2L << 20);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> ZeroCopy.measure("broken",
                file, (f, out) -> out.write(ByteBuffer.allocate(10)), 1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("broken: sent 2097152 bytes, receiver counted 10");
    }

    @Test
    void resultIsFormattedLikeTheBook() {
        assertThat(new ZeroCopy.Result("FileChannel.transferTo", 68, 7584, 65).toString())
                .isEqualTo("FileChannel.transferTo        median    68 ms,  7584 MiB/s, sender CPU   65 ms");
    }
}
