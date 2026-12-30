package com.net.ch10;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class LineShopTest {

    @Test
    void knowsPricesAndOrders() {
        assertThat(answer("PRICE tea")).isEqualTo("OK 320");
        assertThat(answer("PRICE th\u00e9 vert")).isEqualTo("OK 410");   // with a space
        assertThat(answer("ORDER 2 tea")).isEqualTo("OK 640");
        assertThat(answer("ORDER 9999 th\u00e9 vert")).isEqualTo("OK 4099590");
    }

    @Test
    void refusesWhatTheSpecificationDoesNotAllow() {
        for (String number : new String[] {"0", "05", "+5", "10000", "\u0665", "2x"}) {
            assertThat(answer("ORDER " + number + " tea")).as(number)
                    .isEqualTo("ERR number from 1 to 9999");
        }
        assertThat(answer("ORDER 2")).isEqualTo("ERR number from 1 to 9999");
        assertThat(answer("price tea")).isEqualTo("ERR unknown command");
        assertThat(answer("")).isEqualTo("ERR unknown command");
        assertThat(answer("PRICE coffee")).isEqualTo("ERR no such tea");
        assertThat(LineShop.answer("PRICE th\u00e9 vert"
                .getBytes(StandardCharsets.ISO_8859_1))).isEqualTo("ERR not UTF-8");
    }

    @Test
    void aLineEndsWithLfAndMayHaveACrBeforeIt() throws IOException {
        assertThat(read("a\r\n")).isEqualTo("a");
        assertThat(read("a\rb\n")).isEqualTo("a\rb");
        assertThat(read("\n")).isEmpty();
        assertThat(read("half a line")).isNull();
    }

    @Test
    void aLineHasAtMost200Bytes() throws IOException {
        assertThat(read("x".repeat(200) + "\n")).hasSize(200);
        assertThatThrownBy(() -> read("x".repeat(201) + "\n"))
                .isInstanceOf(IOException.class).hasMessageContaining("200");
    }

    @Test
    @Timeout(20)
    void answersEachLineOfAConnectionWithCrLf() throws IOException {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 5, loopback);
             Socket client = new Socket(loopback, listener.getLocalPort())) {
            Socket accepted = listener.accept();
            Thread.ofVirtual().start(() -> LineShop.serve(accepted));
            client.getOutputStream().write("PRICE tea\nORDER 3 tea\n".getBytes(UTF_8));
            client.shutdownOutput();

            assertThat(new String(client.getInputStream().readAllBytes(), UTF_8))
                    .isEqualTo("OK 320\r\nOK 960\r\n");
        }
    }

    private static String answer(String line) {
        return LineShop.answer(line.getBytes(UTF_8));
    }

    private static String read(String bytes) throws IOException {
        byte[] line = LineShop.readLine(new ByteArrayInputStream(bytes.getBytes(UTF_8)));
        return line == null ? null : new String(line, UTF_8);
    }
}
