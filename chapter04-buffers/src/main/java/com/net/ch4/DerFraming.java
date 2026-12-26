package com.net.ch4;

import com.sun.management.ThreadMXBean;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Consumer;
import org.bouncycastle.asn1.ASN1InputStream;
import org.bouncycastle.asn1.ASN1OctetString;
import org.bouncycastle.asn1.ASN1Primitive;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.util.io.Streams;

/** DER as a length-prefixed frame format, read with Bouncy Castle and a limit. */
public class DerFraming {

    static final HexFormat HEX = HexFormat.of();
    static final int LIMIT = 1 << 20;                     // 1 MiB per object
    static final ThreadMXBean THREADS =
            (ThreadMXBean) ManagementFactory.getThreadMXBean();

    /** The five hostile headers of the book. */
    static final String[] HEADERS = {"04847fffffff", "048406400000", "04810548656c6c6f",
                                     "0480", "04ff"};

    /** One header, and what the parser said with a limit of 1 MiB and with the default. */
    record Hostile(String header, String limited, String byDefault) { }

    record Findings(List<String> headers, List<Integer> received, List<Hostile> hostile,
            String pipeAllLimited) { }

    static void main() throws Exception {
        run(IO::println);
    }

    static Findings run(Consumer<String> log) throws Exception {
        List<String> headers = new ArrayList<>();
        for (int size : new int[] {5, 200, 70_000}) {
            byte[] der = new DEROctetString(new byte[size]).getEncoded();
            String header = HEX.formatHex(der, 0, der.length - size);
            headers.add(header);
            log.accept("OCTET STRING of %,6d bytes: header %s".formatted(size, header));
        }

        List<Integer> received = new ArrayList<>();
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 50, loopback);
                Socket sender = new Socket(loopback, listener.getLocalPort());
                Socket receiver = listener.accept()) {
            OutputStream out = sender.getOutputStream();
            for (int size : new int[] {5, 200, 70_000}) {
                out.write(new DEROctetString(new byte[size]).getEncoded());
            }
            sender.shutdownOutput();
            InputStream raw = receiver.getInputStream();
            ASN1InputStream in = new ASN1InputStream(raw, LIMIT);
            for (ASN1Primitive p; (p = in.readObject()) != null; ) {
                byte[] octets = ASN1OctetString.getInstance(p).getOctets();
                received.add(octets.length);
                log.accept("read from the socket: OCTET STRING of "
                        + octets.length + " bytes");
            }
        }

        List<Hostile> hostile = new ArrayList<>();
        for (String h : HEADERS) {
            Hostile r = new Hostile(h, parse(h, LIMIT), parse(h, -1));
            hostile.add(r);
            log.accept(h);
            log.accept("  limit 1 MiB: " + r.limited());
            log.accept("  default:     " + r.byDefault());
        }

        String overflow = pipeAllLimited(2 << 20, LIMIT);
        log.accept("pipeAllLimited, 2 MiB body, 1 MiB limit: " + overflow);
        return new Findings(headers, received, hostile, overflow);
    }

    /** Copies a body of the given size with a limit; returns the exception, or "copied". */
    static String pipeAllLimited(int bodySize, long limit) {
        byte[] body = new byte[bodySize];                 // then end of stream
        try {
            Streams.pipeAllLimited(new ByteArrayInputStream(body), limit,
                    OutputStream.nullOutputStream());
            return "copied";
        } catch (IOException e) {
            return e.getClass().getSimpleName() + ": " + e.getMessage();
        }
    }

    /** Parses one object; limit -1 means BC's default for a stream. */
    static String parse(String hex, int limit) {
        InputStream raw = new BufferedInputStream(
                new ByteArrayInputStream(HEX.parseHex(hex)));  // like a socket
        long before = THREADS.getCurrentThreadAllocatedBytes();
        try (ASN1InputStream in = limit < 0 ? new ASN1InputStream(raw)
                : new ASN1InputStream(raw, limit)) {
            ASN1Primitive p = in.readObject();
            byte[] octets = ASN1OctetString.getInstance(p).getOctets();
            return "accepted " + octets.length + " bytes, DER re-encoding "
                    + HEX.formatHex(p.getEncoded("DER"));
        } catch (IOException | RuntimeException e) {
            long mib = (THREADS.getCurrentThreadAllocatedBytes() - before) >> 20;
            return e.getMessage() + (mib > 0 ? " (" + mib + " MiB allocated)" : "");
        }
    }
}
