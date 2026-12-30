package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.ByteBuffer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Timeout(20)
class LossyLinkTest {

    @ParameterizedTest
    @CsvSource({
        "NONE,    8, 320",
        "REQUEST, 0, 0",        // the desk sees nothing
        "ANSWER,  0, 320",      // the desk takes the money, the client hears nothing
    })
    void theClientCannotTellWhetherTheDeskTookTheMoney(
            LossyLink.Loss loss, int answerBytes, long charged) throws IOException {
        try (CashDesk desk = new CashDesk(0);
                LossyLink link = new LossyLink(desk.port(), () -> loss)) {
            assertThat(pay(link)).hasSize(answerBytes);
            assertThat(desk.charged()).isEqualTo(charged);
        }
    }

    @Test
    void asksForTheNextLossOnceForEachConnection() throws IOException {
        var losses = new java.util.ArrayDeque<>(java.util.List.of(
                LossyLink.Loss.REQUEST, LossyLink.Loss.NONE));
        try (CashDesk desk = new CashDesk(0);
                LossyLink link = new LossyLink(desk.port(), losses::remove)) {
            assertThat(pay(link)).isEmpty();
            assertThat(pay(link)).hasSize(8);
            assertThat(losses).isEmpty();
        }
    }

    /** Sends one payment of 320 cents, and returns all that comes back. */
    private static byte[] pay(LossyLink link) throws IOException {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), link.port())) {
            s.getOutputStream().write(
                    ByteBuffer.allocate(12).putLong(1).putInt(320).array());
            return s.getInputStream().readAllBytes();
        }
    }
}
