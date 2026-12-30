package com.net.ch10;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.HexFormat;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The Java side against the Python programs in peers/. Skipped without python3. */
@Timeout(30)
class PythonPeersTest {

    @BeforeAll
    static void needsPython() {
        boolean found;
        try {
            found = new ProcessBuilder("python3", "--version")
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start().waitFor() == 0;
        } catch (IOException | InterruptedException e) {
            found = false;
        }
        assumeTrue(found, "python3 is not installed");
    }

    @Test
    void thePythonClientOrdersFromTheJavaShop() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 5, loopback)) {
            Thread.ofVirtual().start(() -> {
                try {
                    BinaryShop.serve(listener.accept());
                } catch (IOException e) {
                    // the listener was closed: the client never came
                }
            });
            Process client = python("peers/client.py",
                    String.valueOf(listener.getLocalPort()));

            String output = new String(client.getInputStream().readAllBytes(), UTF_8);

            assertThat(client.waitFor()).isZero();
            assertThat(output.lines()).contains(
                    "order 1001 costs 640 cents",
                    "order 4294967096 costs 1230 cents");
        }
    }

    @Test
    void thePythonEchoReadsTheValuesAndWritesTheSameBytes() throws Exception {
        Order order = new Order(Order.U32, 410, 0xffff, "th\u00e9 vert");

        assertThat(echo(order)).isEqualTo(
                expected("4294967295|410|65535|th\u00e9 vert", order));
    }

    @Test
    void withTheWrongSignTheBytesAreRightButTheValueIsNot() throws Exception {
        Order order = new Order(4_294_967_096L, 320, 1, "tea");

        assertThat(echo(order, "signed")).isEqualTo(
                expected("-200|320|1|tea", order));
    }

    /** Sends one order to echo.py, and returns everything that comes back. */
    private static String echo(Order order, String... arguments) throws Exception {
        Process peer = python("peers/echo.py", arguments);
        try (var out = peer.getOutputStream()) {
            out.write(order.toBytes());
        }
        byte[] answer = peer.getInputStream().readAllBytes();
        assertThat(peer.waitFor()).isZero();
        return HexFormat.of().formatHex(answer);
    }

    /** The line with the values, then the bytes of the order again, all as hexadecimal. */
    private static String expected(String values, Order order) {
        return HexFormat.of().formatHex((values + "\n").getBytes(UTF_8))
                + HexFormat.of().formatHex(order.toBytes());
    }

    private static Process python(String script, String... arguments) throws IOException {
        var command = new java.util.ArrayList<String>();
        command.add("python3");
        command.add(script);                       // relative to the module folder
        command.addAll(java.util.List.of(arguments));
        var builder = new ProcessBuilder(command)
                .redirectError(ProcessBuilder.Redirect.INHERIT);
        builder.environment().put("PYTHONDONTWRITEBYTECODE", "1");
        return builder.start();
    }
}
