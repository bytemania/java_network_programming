package com.net.ch3;

import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Random;
import org.bouncycastle.crypto.macs.SipHash;
import org.bouncycastle.crypto.params.KeyParameter;

/** RFC 6528 initial sequence numbers and SYN cookies, keyed with SipHash-2-4. */
public class SynCookies {

    static final int[] MSS_TABLE = {536, 1300, 1440, 1460};   // as in Linux
    static final int MAX_AGE = 2;                              // minutes
    static final String VECTOR = "e545be4961ca29a1";           // reference SipHash-2-4

    final byte[] isnKey = new byte[16], key1 = new byte[16], key2 = new byte[16];

    SynCookies(Random random) {
        random.nextBytes(isnKey);
        random.nextBytes(key1);
        random.nextBytes(key2);
    }

    static void main(String[] args) {
        int guesses = args.length > 0 ? Integer.parseInt(args[0]) : 10_000_000;
        String vector = vector();
        IO.println("SipHash-2-4 vector: " + vector
                + (vector.equals(VECTOR) ? " (matches)" : " (WRONG)"));

        SynCookies s = new SynCookies(new SecureRandom());
        int server = 0xc6336414, client = 0xc000020a;  // 198.51.100.20, 192.0.2.10
        long t = System.nanoTime() / 4_000;          // the 4-microsecond clock
        IO.println("ISN for client port 49194:           %08x"
                .formatted(s.isn(server, 7070, client, 49194, t)));
        IO.println("ISN for client port 49195:           %08x"
                .formatted(s.isn(server, 7070, client, 49195, t)));
        IO.println("ISN for client port 49194, 1 ms on:  %08x"
                .formatted(s.isn(server, 7070, client, 49194, t + 250)));

        int x = 0x1f3a2b4c;                          // the client's ISN
        int now = (int) (System.currentTimeMillis() / 60_000);
        int cookie = s.cookie(client, 49194, server, 7070, x, 1460, now);
        IO.println("SYN-ACK cookie for MSS 1460: %08x".formatted(cookie));
        show("ACK at once", s.check(cookie, client, 49194, server, 7070, x, now));
        show("ACK 1 minute later",
                s.check(cookie, client, 49194, server, 7070, x, now + 1));
        show("ACK 2 minutes later",
                s.check(cookie, client, 49194, server, 7070, x, now + 2));
        show("ACK from port 49195",
                s.check(cookie, client, 49195, server, 7070, x, now));
        int c1400 = s.cookie(client, 49194, server, 7070, x, 1400, now);
        show("SYN with MSS 1400, its ACK",
                s.check(c1400, client, 49194, server, 7070, x, now));

        int accepted = blindGuesses(s, new SecureRandom(), guesses, client, 49194,
                server, 7070, x, now);
        IO.println("random ACKs accepted: %d of %d".formatted(accepted, guesses));
    }

    /** SipHash-2-4 test vector: key 00..0f, message 00..0e (15 bytes). */
    static String vector() {
        byte[] k = new byte[16], m = new byte[15], out = new byte[8];
        for (int i = 0; i < 16; i++) {
            k[i] = (byte) i;
        }
        System.arraycopy(k, 0, m, 0, 15);
        SipHash test = new SipHash();
        test.init(new KeyParameter(k));
        test.update(m, 0, m.length);
        test.doFinal(out, 0);
        return HexFormat.of().formatHex(out);
    }

    /** Tries random acknowledgment numbers, as a blind attacker would; counts hits. */
    static int blindGuesses(SynCookies s, Random attacker, int guesses, int client,
            int clientPort, int server, int serverPort, int clientIsn, int minute) {
        int accepted = 0;
        for (int i = 0; i < guesses; i++) {
            int guess = attacker.nextInt();
            if (s.check(guess, client, clientPort, server, serverPort, clientIsn,
                    minute) > 0) {
                accepted++;
            }
        }
        return accepted;
    }

    static void show(String ack, int mss) {
        IO.println("%-27s %s".formatted(ack + ":",
                mss > 0 ? "accepted, MSS " + mss : "rejected"));
    }

    /** RFC 6528: ISN = M + F(localip, localport, remoteip, remoteport, secretkey). */
    int isn(int localIp, int localPort, int remoteIp, int remotePort, long clock) {
        return (int) clock + (int) hash(isnKey, localIp, localPort, remoteIp,
                remotePort, 0);
    }

    /** The server's ISN in the SYN-ACK: it holds the time and the MSS, no state. */
    int cookie(int saddr, int sport, int daddr, int dport, int clientIsn, int mss,
            int minute) {
        int index = 0;
        for (int i = MSS_TABLE.length - 1; i > 0; i--) {
            if (mss >= MSS_TABLE[i]) {
                index = i;
                break;
            }
        }
        return (int) hash(key1, saddr, sport, daddr, dport, 0) + clientIsn
                + (minute << 24)
                + (((int) hash(key2, saddr, sport, daddr, dport, minute) + index)
                        & 0xffffff);
    }

    /** Checks the cookie (the ACK number minus 1); returns the MSS, or 0. */
    int check(int cookie, int saddr, int sport, int daddr, int dport, int clientIsn,
            int minute) {
        cookie -= (int) hash(key1, saddr, sport, daddr, dport, 0) + clientIsn;
        int age = (minute - (cookie >>> 24)) & 0xff;
        if (age >= MAX_AGE) {
            return 0;                                         // too old, or forged
        }
        int index = (cookie - (int) hash(key2, saddr, sport, daddr, dport,
                minute - age)) & 0xffffff;
        return index < MSS_TABLE.length ? MSS_TABLE[index] : 0;
    }

    /** SipHash-2-4 of the two addresses, the two ports and a counter. */
    static long hash(byte[] key, int a1, int p1, int a2, int p2, int count) {
        byte[] in = ByteBuffer.allocate(16).putInt(a1).putInt(a2)
                .putInt(p1 << 16 | p2).putInt(count).array();
        SipHash mac = new SipHash();
        mac.init(new KeyParameter(key));
        mac.update(in, 0, in.length);
        return mac.doFinal();
    }
}
