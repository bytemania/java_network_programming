package com.net.ch12;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Two hellos, and then a signature from each side inside the new channel. */
final class Handshake {

    private Handshake() {
    }

    /** The client knows the public key of the server before it connects. */
    static Channel client(Socket s, List<String> names, Identity me,
            PublicKey server) throws IOException, GeneralSecurityException {
        DataInputStream in = start(s);
        Map<String, KeyExchange> exchanges = new LinkedHashMap<>();
        Map<String, byte[]> offers = new LinkedHashMap<>();
        for (String name : names) {
            exchanges.put(name, KeyExchange.of(name));
            offers.put(name, exchanges.get(name).offer());
        }
        byte[] first = new Hello(offers).toFrame();
        s.getOutputStream().write(first);

        byte[] second = Frames.read(in);
        Map<String, byte[]> answer = Hello.parse(second).parts();
        String chosen = choose(names, answer);
        byte[] secret = exchanges.get(chosen).finish(answer.get(chosen));
        KeySchedule keys = KeySchedule.of(secret, first, second);
        Channel channel = new Channel(s, in, new FrameCipher(keys.toServer()),
                new FrameCipher(keys.toClient()));
        Identity.check(server, "server", keys.hash(), next(channel));
        channel.send(me.name().getBytes(StandardCharsets.UTF_8));
        channel.send(me.sign("client", keys.hash()));
        return channel;
    }

    /** The server knows the public keys of its clients. */
    static Channel server(Socket s, List<String> names, Identity me,
            Map<String, PublicKey> clients)
            throws IOException, GeneralSecurityException {
        DataInputStream in = start(s);
        byte[] first = Frames.read(in);
        Map<String, byte[]> offers = Hello.parse(first).parts();
        String chosen = choose(names, offers);
        KeyExchange.Answer answer = KeyExchange.of(chosen).accept(offers.get(chosen));
        byte[] second = new Hello(Map.of(chosen, answer.reply())).toFrame();
        s.getOutputStream().write(second);

        KeySchedule keys = KeySchedule.of(answer.secret(), first, second);
        Channel channel = new Channel(s, in, new FrameCipher(keys.toClient()),
                new FrameCipher(keys.toServer()));
        channel.send(me.sign("server", keys.hash()));
        String client = new String(next(channel), StandardCharsets.UTF_8);
        byte[] signature = next(channel);
        if (!clients.containsKey(client)) {
            throw new GeneralSecurityException("unknown client");
        }
        Identity.check(clients.get(client), "client", keys.hash(), signature);
        return channel;
    }

    /** Sets the socket up and buffers its input. */
    private static DataInputStream start(Socket s) throws IOException {
        s.setTcpNoDelay(true);
        s.setSoTimeout(5_000);
        return new DataInputStream(new BufferedInputStream(s.getInputStream()));
    }

    /** The first of my names that the other side has too. */
    private static String choose(List<String> mine, Map<String, byte[]> theirs)
            throws GeneralSecurityException {
        return mine.stream().filter(theirs::containsKey).findFirst().orElseThrow(
                () -> new GeneralSecurityException("no key exchange in common"));
    }

    /** A message that must come: the other side may not end here. */
    private static byte[] next(Channel channel)
            throws IOException, GeneralSecurityException {
        byte[] message = channel.receive();
        if (message == null) {
            throw new GeneralSecurityException("ended during the handshake");
        }
        return message;
    }
}
