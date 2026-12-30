package com.net.ch11;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.ByteBuffer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(20)
class CashDeskTest {

    @Test
    void eachPaymentGetsTheNextReceiptAlsoWithTheSameNumber() throws IOException {
        try (CashDesk desk = new CashDesk(0)) {
            assertThat(pay(desk, 1, 320)).isEqualTo(1);
            assertThat(pay(desk, 1, 320)).isEqualTo(2);       // the number is not used yet
            assertThat(desk.charged()).isEqualTo(640);
        }
    }

    @Test
    void refusesAnAmountThatIsNotPositive() throws IOException {
        try (CashDesk desk = new CashDesk(0)) {
            assertThat(pay(desk, 1, 0)).isEqualTo(CashDesk.REFUSED);
            assertThat(pay(desk, 2, -5)).isEqualTo(CashDesk.REFUSED);
            assertThat(desk.charged()).isZero();
        }
    }

    @Test
    void halfARequestTakesNothing() throws IOException {
        try (CashDesk desk = new CashDesk(0)) {
            try (Socket s = connect(desk)) {
                s.getOutputStream().write(new byte[11]);      // one byte short
                s.shutdownOutput();

                assertThat(s.getInputStream().read()).isEqualTo(-1);
            }
            assertThat(desk.charged()).isZero();
        }
    }

    private static long pay(CashDesk desk, long number, int cents) throws IOException {
        try (Socket s = connect(desk)) {
            s.getOutputStream().write(
                    ByteBuffer.allocate(12).putLong(number).putInt(cents).array());
            return new DataInputStream(s.getInputStream()).readLong();
        }
    }

    private static Socket connect(CashDesk desk) throws IOException {
        return new Socket(InetAddress.getLoopbackAddress(), desk.port());
    }
}
