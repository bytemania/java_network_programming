package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.EOFException;
import java.io.IOException;
import java.net.ProtocolException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class HelloTest {

    @Test
    void parsesWhatItWroteInTheSameOrder() throws IOException {
        Map<String, byte[]> parts = new LinkedHashMap<>();
        parts.put("hybrid", new byte[] {1, 2, 3});
        parts.put("x25519", new byte[] {4});

        Hello read = Hello.parse(new Hello(parts).toFrame());

        assertThat(read.parts().keySet()).containsExactly("hybrid", "x25519");
        assertThat(read.parts().get("hybrid")).containsExactly(1, 2, 3);
        assertThat(read.parts().get("x25519")).containsExactly(4);
    }

    @Test
    void startsWithTheLengthTheVersionAndTheNumberOfParts() throws IOException {
        byte[] frame = new Hello(Map.of("ab", new byte[] {9})).toFrame();

        assertThat(frame).containsExactly(
                0, 0, 0, 9,          // length
                1, 1,                // version, one part
                0, 2, 'a', 'b',      // name
                0, 1, 9);            // its bytes
    }

    @Test
    void refusesAnotherVersion() {
        byte[] frame = Frames.wrap(new byte[] {2, 0});

        assertThatThrownBy(() -> Hello.parse(frame))
                .isInstanceOf(ProtocolException.class).hasMessage("unknown version");
    }

    @Test
    void refusesAPartThatIsShorterThanItSays() {
        byte[] frame = Frames.wrap(new byte[] {1, 1, 0, 1, 'a', 0, 5, 9});

        assertThatThrownBy(() -> Hello.parse(frame)).isInstanceOf(EOFException.class);
    }
}
