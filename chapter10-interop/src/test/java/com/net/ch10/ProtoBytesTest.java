package com.net.ch10;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.InvalidProtocolBufferException;
import com.net.ch10.pb.TeaOrder;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProtoBytesTest {

    @Test
    void aVarintHasSevenBitsInEachByte() {
        assertThat(varint(0)).isEqualTo("00");
        assertThat(varint(127)).isEqualTo("7f");
        assertThat(varint(128)).isEqualTo("80 01");
        assertThat(varint(320)).isEqualTo("c0 02");
        assertThat(varint(Order.U32)).isEqualTo("ff ff ff ff 0f");
    }

    @Test
    void theHandWrittenBytesAreThoseOfTheLibrary() throws InvalidProtocolBufferException {
        Order[] orders = {
            new Order(1001, 320, 2, "Earl Grey"), new Order(0, 0, 0, ""),
            new Order(Order.U32, Order.U32, 0xffff, "th\u00e9".repeat(63))
        };
        for (Order o : orders) {
            TeaOrder generated = TeaOrder.newBuilder().setId((int) o.id())
                    .setCents((int) o.cents()).setQuantity(o.quantity()).setTea(o.tea())
                    .build();

            assertThat(ProtoBytes.encode(o)).isEqualTo(generated.toByteArray());
            assertThat(TeaOrder.parseFrom(ProtoBytes.encode(o))).isEqualTo(generated);
        }
    }

    @Test
    void writesTheOrderIntoTheFolderOfTheArgument(@TempDir Path folder) throws IOException {
        ProtoBytes.main(new String[] {folder.toString()});

        assertThat(Files.readAllBytes(folder.resolve("order.bin")))
                .isEqualTo(ProtoBytes.encode(new Order(1001, 320, 2, "Earl Grey")));
    }

    private static String varint(long n) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ProtoBytes.varint(out, n);
        return ProtoBytes.hex(out.toByteArray());
    }
}
