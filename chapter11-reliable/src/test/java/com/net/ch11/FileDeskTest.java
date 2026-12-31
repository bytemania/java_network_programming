package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.Arrays;
import java.util.function.IntSupplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(20)
class FileDeskTest {

    private static final byte[] FILE = "0123456789".getBytes();

    private record Answer(byte[] hash, long size, long offset, byte[] bytes) { }

    @Test
    void sendsTheRestFromThePositionIfItIsTheSameFile() throws IOException {
        try (FileDesk desk = new FileDesk(FILE, () -> 100)) {
            Answer answer = ask(desk, FileDesk.sha256(FILE), 4);

            assertThat(answer.hash()).isEqualTo(FileDesk.sha256(FILE));
            assertThat(answer.size()).isEqualTo(10);
            assertThat(answer.offset()).isEqualTo(4);
            assertThat(answer.bytes()).asString().isEqualTo("456789");
        }
    }

    @Test
    void startsFromTheBeginningForAnotherFileOrAnImpossiblePosition() throws IOException {
        byte[] same = FileDesk.sha256(FILE);
        byte[] other = new byte[FileDesk.HASH];
        try (FileDesk desk = new FileDesk(FILE, () -> 100)) {
            for (Answer a : new Answer[] {
                    ask(desk, other, 4), ask(desk, same, -1), ask(desk, same, 11)}) {
                assertThat(a.offset()).isZero();
                assertThat(a.bytes()).isEqualTo(FILE);
            }
            assertThat(ask(desk, same, 10).bytes()).isEmpty();   // nothing is missing
        }
    }

    @Test
    void theConnectionBreaksAfterSomeBytesAndTheDeskCountsThem() throws Exception {
        IntSupplier three = () -> 3;
        try (FileDesk desk = new FileDesk(FILE, three)) {
            assertThat(ask(desk, FileDesk.sha256(FILE), 0).bytes()).asString()
                    .isEqualTo("012");
            assertThat(ask(desk, FileDesk.sha256(FILE), 9).bytes()).asString()
                    .isEqualTo("9");

            assertThat(desk.sent).hasValue(4);
        }
    }

    @Test
    void aSilentClientDoesNotBlockOthersAndIsDroppedAtTheDeadline() throws IOException {
        try (FileDesk desk = new FileDesk(FILE, () -> 100);
                Socket silent = new Socket(InetAddress.getLoopbackAddress(),
                        desk.listener.getLocalPort())) {
            silent.setSoTimeout((int) FileDesk.DEADLINE.toMillis() + 5_000);
            long start = System.nanoTime();

            assertThat(ask(desk, FileDesk.sha256(FILE), 0).bytes()).isEqualTo(FILE);
            assertThat(System.nanoTime() - start).isLessThan(FileDesk.DEADLINE.toNanos() / 2);
            assertThat(silent.getInputStream().read()).isEqualTo(-1);
        }
    }

    private static Answer ask(FileDesk desk, byte[] hash, long offset) throws IOException {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(),
                desk.listener.getLocalPort())) {
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            out.write(Arrays.copyOf(hash, FileDesk.HASH));
            out.writeLong(offset);
            DataInputStream in = new DataInputStream(s.getInputStream());
            return new Answer(in.readNBytes(FileDesk.HASH), in.readLong(), in.readLong(),
                    in.readAllBytes());
        }
    }
}
