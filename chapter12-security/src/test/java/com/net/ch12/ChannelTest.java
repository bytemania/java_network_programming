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
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.AEADBadTagException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class ChannelTest {

    private final byte[] toServer = secret();
    private final byte[] toClient = secret();
    private Socket near, far;
    private Channel client, server;

    @BeforeEach
    void connect() throws IOException, GeneralSecurityException {
        try (ServerSocket listener = new ServerSocket(0, 1,
                InetAddress.getLoopbackAddress())) {
            near = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort());
            far = listener.accept();
        }
        near.setSoTimeout(5_000);
        far.setSoTimeout(5_000);
        client = new Channel(near, new DataInputStream(near.getInputStream()),
                new FrameCipher(toServer), new FrameCipher(toClient));
        server = new Channel(far, new DataInputStream(far.getInputStream()),
                new FrameCipher(toClient), new FrameCipher(toServer));
    }

    @AfterEach
    void close() throws IOException {
        client.close();
        server.close();
    }

    @Test
    void sendsBothWaysAndReturnsNullAfterTheEnd()
            throws IOException, GeneralSecurityException {
        client.send(new byte[] {1, 2, 3});
        client.send(new byte[0]);
        client.end();
        server.send(new byte[] {4});

        assertThat(server.receive()).containsExactly(1, 2, 3);
        assertThat(server.receive()).isEmpty();
        assertThat(server.receive()).isNull();
        assertThat(client.receive()).containsExactly(4);
    }

    @Test
    void closingWithoutEndIsReportedAsACut() throws IOException, GeneralSecurityException {
        client.send(new byte[] {1});
        client.close();

        assertThat(server.receive()).containsExactly(1);
        assertThatThrownBy(server::receive).isInstanceOf(EOFException.class);
    }

    @Test
    void carriesTheLongestMessageAndRefusesALongerOne()
            throws Exception {
        byte[] longest = secret(Channel.MAX);
        Thread sending = Thread.ofVirtual().start(() -> {
            try {
                client.send(longest);
            } catch (IOException | GeneralSecurityException e) {
                throw new IllegalStateException(e);
            }
        });

        assertThat(server.receive()).isEqualTo(longest);
        sending.join();
        assertThatThrownBy(() -> client.send(new byte[Channel.MAX + 1]))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refusesAChangedFrameAndAnUnknownType()
            throws IOException, GeneralSecurityException {
        byte[] unknown = new FrameCipher(toServer).seal(new byte[] {9});
        near.getOutputStream().write(unknown);

        assertThatThrownBy(server::receive).isInstanceOf(ProtocolException.class);

        near.getOutputStream().write(unknown);             // the same frame again
        assertThatThrownBy(server::receive).isInstanceOf(AEADBadTagException.class);
    }

    private static byte[] secret() {
        return secret(44);
    }

    private static byte[] secret(int length) {
        byte[] bytes = new byte[length];
        new SecureRandom().nextBytes(bytes);
        return bytes;
    }
}
