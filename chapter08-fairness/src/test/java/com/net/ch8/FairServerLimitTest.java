package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class FairServerLimitTest {

    @Test
    void sendsAllAnswersAfterTheClientHasStoppedSending() throws IOException {
        FairServer server = new FairServer(FairServer.Lines.PER_CLIENT);
        try (Socket s = connect(server)) {
            send(s, 100);
            s.shutdownOutput();                              // "that was all"
            DataInputStream in = new DataInputStream(s.getInputStream());

            long sum = 0;
            for (int i = 0; i < 100; i++) {
                sum += in.readLong();
            }

            assertThat(sum).isEqualTo(99 * 100 / 2);
            assertThat(in.read()).isEqualTo(-1);             // and then it closes
        } finally {
            server.listener.close();
        }
    }

    @Test
    void closesAConnectionWithMoreOpenRequestsThanTheLimit() throws IOException {
        FairServer server = new FairServer(FairServer.Lines.PER_CLIENT);
        try (Socket s = connect(server)) {
            int answered = 0;
            try {
                send(s, 3 * FairServer.OPEN);                // and reads none yet
                DataInputStream in = new DataInputStream(s.getInputStream());
                while (in.read(new byte[8]) > 0) {
                    answered++;
                }
            } catch (IOException reset) {
                // closed with requests unread
            }

            assertThat(answered).isLessThan(FairServer.OPEN);
        } finally {
            server.listener.close();
        }
    }

    private static Socket connect(FairServer server) throws IOException {
        Socket s = new Socket(InetAddress.getLoopbackAddress(),
                server.listener.getLocalPort());
        s.setSoTimeout(10_000);
        return s;
    }

    private static void send(Socket s, int requests) throws IOException {
        var bytes = new java.io.ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeUTF("client");
        for (int i = 0; i < requests; i++) {
            out.writeLong(i);
        }
        s.getOutputStream().write(bytes.toByteArray());      // in one write
    }
}
