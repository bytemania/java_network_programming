package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.security.PublicKey;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class TradeTest {

    private record Ends(String shop, String anna) {
    }

    private static Ends trade(Attacker.Rule rule) throws Exception {
        Identity shop = Identity.create("shop", "Ed25519");
        Identity anna = Identity.create("anna", "Ed25519");
        PublicKey annaKey = anna.keys().getPublic();
        try (ServerSocket listener = new ServerSocket(0, 50,
                        InetAddress.getLoopbackAddress());
                Attacker tap = new Attacker(listener.getLocalPort(), rule)) {
            var sold = CompletableFuture.supplyAsync(
                    () -> Trade.sell(listener, shop, annaKey));
            String bought = Trade.buy(tap.listener.getLocalPort(), anna,
                    shop.keys().getPublic());
            return new Ends(sold.get(), bought);
        }
    }

    @Test
    void withoutAnAttackBothSidesEndWell() throws Exception {
        assertThat(trade((toServer, number, frame) -> List.of(frame)))
                .isEqualTo(new Ends("one, two, three, the end", "thank you"));
    }

    /** To the server: 1 hello, 2 name, 3 signature, then the orders from 4. */
    @Test
    void aRepeatedOrderIsNoticed() throws Exception {
        Ends ends = trade((toServer, number, frame) ->
                toServer && number == 4 ? List.of(frame, frame) : List.of(frame));

        assertThat(ends.shop()).isEqualTo("one, AEADBadTagException");
        assertThat(ends.anna()).isNotEqualTo("thank you");
    }
}
