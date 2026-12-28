package com.net.ch6;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ServiceTest {

    private static Frame ask(byte type, byte[] payload) {
        return Service.answer(new Frame(42, type, payload), "alice");
    }

    @Test
    void pingAnswersOkWithNothingAndKeepsTheRequestNumber() {
        Frame a = ask(Frame.PING, new byte[0]);
        assertThat(a.id()).isEqualTo(42);
        assertThat(a.type()).isEqualTo(Frame.OK);
        assertThat(a.payload()).isEmpty();
    }

    @Test
    void echoReturnsThePayload() {
        assertThat(ask(Frame.ECHO, new byte[]{1, 2, 3}).payload()).containsExactly(1, 2, 3);
    }

    @Test
    void whoamiReturnsTheLoggedInUser() {
        Frame a = ask(Frame.WHOAMI, new byte[0]);
        assertThat(new String(a.payload(), StandardCharsets.UTF_8)).isEqualTo("alice");
    }

    @Test
    void waitSleepsForTheGivenMillisAndEchoesThem() {
        long start = System.nanoTime();
        Frame a = ask(Frame.WAIT, Service.millis(60));
        assertThat((System.nanoTime() - start) / 1_000_000).isGreaterThanOrEqualTo(55);
        assertThat(a.type()).isEqualTo(Frame.OK);
        assertThat(ByteBuffer.wrap(a.payload()).getInt()).isEqualTo(60);
    }

    @Test
    void badRequestsFailButKeepTheirNumber() {
        for (Frame a : new Frame[]{
                ask(Frame.WAIT, new byte[1]),            // payload too short
                ask(Frame.WAIT, Service.millis(-1)),     // negative sleep
                ask((byte) 99, new byte[0]),             // unknown type
                ask(Frame.CHALLENGE, new byte[0])}) {    // a server type is not a request
            assertThat(a.type()).isEqualTo(Frame.FAILED);
            assertThat(a.id()).isEqualTo(42);
            assertThat(a.payload()).isEmpty();
        }
    }

    @Test
    void anInterruptedWaitFailsAndKeepsTheInterruptFlag() {
        Thread.currentThread().interrupt();
        try {
            Frame a = ask(Frame.WAIT, Service.millis(5_000));
            assertThat(a.type()).isEqualTo(Frame.FAILED);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();               // do not leak the flag into other tests
        }
    }

    @Test
    void millisIsFourBytesBigEndian() {
        assertThat(Service.millis(50)).containsExactly(0, 0, 0, 0x32);
    }
}
