package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class ChannelAttacksTest {

    /** The lines of the book. */
    @Test
    void allSevenAttacksAreFound() throws Exception {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            ChannelAttacks.main();
        } finally {
            System.setOut(original);
        }

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "nothing          shop: one, two, three, the end       anna: thank you",
                "change a bit     shop: one, AEADBadTagException       anna: EOFException",
                "send it twice    shop: one, two, AEADBadTagException  anna: EOFException",
                "leave one out    shop: one, AEADBadTagException       anna: EOFException",
                "cut the end off  shop: one, two, three, EOFException  anna: EOFException",
                "weaker exchange  shop: EOFException                   anna: AEADBadTagException",
                "a false shop     shop: EOFException                   anna: not the expected partner",
                "an old session   shop: AEADBadTagException");
    }

    @Test
    void theWeakerHelloOffersOnlyX25519() throws IOException {
        Map<String, byte[]> offers = new LinkedHashMap<>();
        offers.put("hybrid", new byte[] {1});
        offers.put("x25519", new byte[] {2});

        byte[] weaker = ChannelAttacks.withoutHybrid(new Hello(offers).toFrame());

        assertThat(Hello.parse(weaker).parts().keySet()).containsExactly("x25519");
    }
}
