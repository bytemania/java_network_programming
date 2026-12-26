package com.net.appb;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** One HTTP/1.1 request, and a strict parser that knows nothing about sockets. */
record HttpRequest(String method, String target, int minor,
        Map<String, String> headers, byte[] body) {

    static final int MAX_LINE = 8_000;           // RFC 9112, 3: at least 8000
    static final int MAX_HEAD = 16 * 1024;
    static final int MAX_BODY = 16 * 1024;
    static final int MAX_SIZE = MAX_HEAD + MAX_BODY;

    /** The request is refused with this status, and the connection must end. */
    static final class Rejected extends Exception {
        private static final long serialVersionUID = 1;
        final int status;

        Rejected(int status) {
            super("status " + status);
            this.status = status;
        }
    }

    /** Takes one request out of the buffer, or returns null if it is not complete. */
    static HttpRequest parse(ByteBuffer in) throws Rejected {
        while (in.remaining() >= 2 && in.getShort(in.position()) == 0x0D0A) {
            in.position(in.position() + 2);      // empty lines before a request
        }
        int size = headSize(in);
        if (size < 0) {
            return null;
        }
        byte[] head = new byte[size];
        in.get(in.position(), head);             // does not move the position
        String[] lines = new String(head, StandardCharsets.ISO_8859_1).split("\r\n");

        String[] first = lines[0].split(" ", -1);
        require(first.length == 3 && token(first[0]) && !first[1].isEmpty()
                && first[2].matches("HTTP/[0-9]\\.[0-9]"), 400);
        require(first[2].charAt(5) == '1', 505);
        int minor = first[2].charAt(7) == '0' ? 0 : 1;

        Map<String, String> headers = new HashMap<>();
        for (int i = 1; i < lines.length; i++) {
            int colon = lines[i].indexOf(':');
            require(colon > 0 && token(lines[i].substring(0, colon)), 400);
            String name = lines[i].substring(0, colon).toLowerCase(Locale.ROOT);
            String value = lines[i].substring(colon + 1).strip();
            String before = headers.put(name, value);
            if (before != null) {
                require(!name.equals("host") && !name.equals("content-length"), 400);
                headers.put(name, before + ", " + value);
            }
        }
        String host = headers.get("host");
        require(host == null ? minor == 0 : host.matches("[\\w.:\\[\\]-]*"), 400);

        int length = bodyLength(headers, minor);
        if (in.remaining() < size + length) {
            return null;
        }
        byte[] body = new byte[length];
        in.position(in.position() + size).get(body);
        return new HttpRequest(first[0], first[1], minor, headers, body);
    }

    boolean keepAlive() {
        String options = headers.getOrDefault("connection", "");
        return minor == 1 && !options.toLowerCase(Locale.ROOT)
                .matches("(.*,)?\\s*close\\s*(,.*)?");
    }

    /** The bytes up to and including the empty line, or -1 if it is not there yet. */
    private static int headSize(ByteBuffer in) throws Rejected {
        int start = in.position();
        int line = start;
        byte last = 0;
        for (int i = start; i < in.limit(); i++) {
            byte b = in.get(i);
            require((b == '\n') == (last == '\r'), 400);       // only CR LF pairs
            require(b < 0 || b >= ' ' && b != 0x7F
                    || b == '\t' || b == '\r' || b == '\n', 400);
            if (b == '\n') {
                if (i - line == 1) {
                    return i + 1 - start;
                }
                line = i + 1;
            }
            require(line > start || i - start < MAX_LINE, 414);
            require(i - start < MAX_HEAD, 431);
            last = b;
        }
        return -1;
    }

    /** RFC 9112, 6.3. This server reads no chunked bodies. */
    private static int bodyLength(Map<String, String> h, int minor) throws Rejected {
        String length = h.get("content-length");
        if (h.containsKey("transfer-encoding")) {
            throw new Rejected(length == null && minor == 1 ? 411 : 400);
        }
        if (length == null) {
            return 0;
        }
        require(length.matches("[0-9]+"), 400);
        require(length.length() < 10 && Integer.parseInt(length) <= MAX_BODY, 413);
        require(!h.containsKey("expect"), 417);  // the client repeats without it
        return Integer.parseInt(length);
    }

    private static boolean token(String s) {     // RFC 9110, 5.6.2
        return s.matches("[!#$%&'*+.^_`|~0-9A-Za-z-]+");
    }

    static void require(boolean condition, int status) throws Rejected {
        if (!condition) {
            throw new Rejected(status);
        }
    }
}
