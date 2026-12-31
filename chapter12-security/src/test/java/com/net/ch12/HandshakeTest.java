package com.net.ch12;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Timeout(30)
class HandshakeTest {

    private static final List<String> BOTH = List.of("hybrid", "x25519");
    private static Identity shop, anna, mallory;

    @BeforeAll
    static void identities() throws GeneralSecurityException {
        shop = Identity.create("shop", "Ed25519");
        anna = Identity.create("anna", "Ed25519");
        mallory = Identity.create("mallory", "Ed25519");
    }

    private interface Side<T> {
        T run(Channel channel) throws Exception;
    }

    /** The server does its handshake and then the given work in another thread. */
    private static <T> void talk(List<String> offered, List<String> accepted, Identity client,
            PublicKey expected, Side<T> serverWork, Side<Void> clientWork) throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
                ExecutorService thread = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<T> served = thread.submit(() -> {
                try (Socket s = listener.accept();
                        Channel channel = Handshake.server(s, accepted, shop,
                                Map.of("anna", anna.keys().getPublic()))) {
                    return serverWork.run(channel);
                }
            });
            Throwable atClient = null;
            try (Socket s = new Socket(InetAddress.getLoopbackAddress(),
                            listener.getLocalPort());
                    Channel channel = Handshake.client(s, offered, client, expected)) {
                clientWork.run(channel);
            } catch (Exception e) {
                atClient = e;
            }
            try {
                served.get();
            } catch (ExecutionException e) {
                throw (Exception) e.getCause();            // the server's reason first
            }
            if (atClient != null) {
                throw (Exception) atClient;
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"hybrid", "x25519"})
    void bothSidesCanTalkAfterwards(String exchange) throws Exception {
        talk(List.of(exchange), BOTH, anna, shop.keys().getPublic(),
                server -> {
                    assertThat(server.receive()).containsExactly(1);
                    server.send(new byte[] {2});
                    server.end();
                    return null;
                },
                client -> {
                    client.send(new byte[] {1});
                    assertThat(client.receive()).containsExactly(2);
                    assertThat(client.receive()).isNull();
                    return null;
                });
    }

    @Test
    void theClientRefusesAServerWithAnotherKey() {
        assertThatThrownBy(() -> {
            try (ServerSocket listener = new ServerSocket(0, 1,
                            InetAddress.getLoopbackAddress());
                    ExecutorService thread = Executors.newVirtualThreadPerTaskExecutor()) {
                thread.submit(() -> {
                    try (Socket s = listener.accept()) {
                        return Handshake.server(s, BOTH, mallory,      // not the shop
                                Map.of("anna", anna.keys().getPublic()));
                    }
                });
                try (Socket s = new Socket(InetAddress.getLoopbackAddress(),
                        listener.getLocalPort())) {
                    Handshake.client(s, BOTH, anna, shop.keys().getPublic());
                }
            }
        }).hasMessage("not the expected partner");
    }

    @Test
    void theServerRefusesAnUnknownNameAndAFalseSignature() throws Exception {
        assertThatThrownBy(() -> refusedByServer(mallory))
                .hasMessage("unknown client");
        assertThatThrownBy(() -> refusedByServer(new Identity("anna", mallory.keys())))
                .hasMessage("not the expected partner");
    }

    private static void refusedByServer(Identity client) throws Exception {
        talk(BOTH, BOTH, client, shop.keys().getPublic(), server -> null, channel -> null);
    }

    @Test
    void withoutAnExchangeInCommonThereIsNoChannel() {
        assertThatThrownBy(() -> talk(List.of("x25519"), List.of("hybrid"), anna,
                shop.keys().getPublic(), server -> null, channel -> null))
                .hasMessage("no key exchange in common");
    }
}
