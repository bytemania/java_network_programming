package com.net.ch10;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Sends many orders to a peer in another language and compares the answers. */
public class CrossTest {

    static final String[] NAMES = {"", "tea", "th\u00e9 vert", "\u8336",
        "\ud83c\udf75", "x".repeat(255)};

    static void main(String[] args) throws Exception {
        List<String> command = new ArrayList<>(List.of("python3", peerScript()));
        command.addAll(List.of(args));
        Process peer = new ProcessBuilder(command)
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        DataInputStream in = new DataInputStream(
                new BufferedInputStream(peer.getInputStream()));
        int wrongBytes = 0;
        int wrongValues = 0;
        String example = "";
        List<Order> orders = orders();
        for (Order o : orders) {
            byte[] sent = o.toBytes();
            peer.getOutputStream().write(sent);
            peer.getOutputStream().flush();
            String expected = o.id() + "|" + o.cents() + "|" + o.quantity()
                    + "|" + o.tea();
            String values = readLine(in);
            if (!values.equals(expected)) {
                wrongValues++;
                example = "sent id " + o.id() + ", the peer read "
                        + values.substring(0, values.indexOf('|'));
            }
            if (!Arrays.equals(in.readNBytes(sent.length), sent)) {
                wrongBytes++;
            }
        }
        peer.getOutputStream().close();
        IO.println(orders.size() + " orders, exit code " + peer.waitFor());
        IO.println("different bytes:  " + wrongBytes);
        IO.println("different values: " + wrongValues + "  " + example);
    }

    /** echo.py, started from the module folder or from the root of the project. */
    static String peerScript() {
        String here = "peers/echo.py";
        return Files.exists(Path.of(here)) ? here : "chapter10-interop/" + here;
    }

    /** First the values at the limits, then random ones, always the same. */
    static List<Order> orders() {
        List<Order> list = new ArrayList<>();
        for (long n : new long[] {0, 1, 0x7fff_ffffL, 0x8000_0000L, Order.U32}) {
            for (String name : NAMES) {
                list.add(new Order(n, n, (int) (n & 0xffff), name));
            }
        }
        Random random = new Random(10);
        while (list.size() < 10_000) {
            list.add(new Order(random.nextLong(Order.U32 + 1),
                    random.nextLong(Order.U32 + 1), random.nextInt(0x1_0000),
                    NAMES[random.nextInt(NAMES.length)]));
        }
        return list;
    }

    static String readLine(DataInputStream in) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        for (int b; (b = in.readUnsignedByte()) != '\n'; ) {
            line.write(b);
        }
        return line.toString(StandardCharsets.UTF_8);
    }
}
