package com.net.ch8;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import org.junit.jupiter.api.Test;

class TcpSharesTest {

    private static List<String> printed(Runnable program) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        System.setOut(new PrintStream(bytes, true));
        try {
            program.run();
        } finally {
            System.setOut(console);
        }
        return bytes.toString().replace(',', '.').lines().toList();
    }

    /** Nothing is random, so every run prints what the book shows. */
    @Test
    void printsTheNumbersOfTheBook() {
        assertThat(printed(TcpShares::main)).containsExactly(
                "two connections. one starts late",
                "  t=  0  A  90.0  B   1.0",
                "  t= 40  A  44.3  B  22.0",
                "  t= 80  A  52.6  B  41.5",
                "  t=120  A  36.4  B  33.6",
                "  t=160  A  49.7  B  48.3",
                "  t=200  A  37.2  B  36.8",
                "  later. on average: A 50 %. B 50 %",
                "client A opens four connections. client B one",
                "  t=  0  A  80.0  B   1.0",
                "  t= 40  A  49.0  B  11.1",
                "  t= 80  A  76.1  B  18.9",
                "  t=120  A  60.0  B  15.0",
                "  t=160  A  44.0  B  11.0",
                "  t=200  A  72.0  B  18.0",
                "  later. on average: A 80 %. B 20 %");
    }

    @Test
    void theSharesComeTogetherWhateverTheStart() {
        List<String> lines = printed(() -> TcpShares.simulate(new double[] {5, 70}));
        assertThat(lines.getLast()).isEqualTo("  later. on average: A 50 %. B 50 %");
    }
}
