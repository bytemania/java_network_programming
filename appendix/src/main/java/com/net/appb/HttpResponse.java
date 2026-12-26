package com.net.appb;

import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** A response: a head with a small body, or a head followed by an open file. */
final class HttpResponse implements Closeable {

    private static final DateTimeFormatter DATE = DateTimeFormatter
            .ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
            .withZone(ZoneOffset.UTC);
    private static final Map<Integer, String> REASONS = Map.ofEntries(
            Map.entry(200, "OK"), Map.entry(400, "Bad Request"),
            Map.entry(404, "Not Found"), Map.entry(405, "Method Not Allowed"),
            Map.entry(408, "Request Timeout"), Map.entry(411, "Length Required"),
            Map.entry(413, "Content Too Large"), Map.entry(414, "URI Too Long"),
            Map.entry(417, "Expectation Failed"),
            Map.entry(431, "Request Header Fields Too Large"),
            Map.entry(500, "Internal Server Error"),
            Map.entry(501, "Not Implemented"),
            Map.entry(505, "HTTP Version Not Supported"));

    final int status;
    final FileChannel file;                      // null when there is none to send
    final long length;                           // of the content, sent or not
    private final byte[] small;
    private final String type;
    private final String allow;

    private HttpResponse(int status, String type, String allow, byte[] small,
            FileChannel file, long length) {
        this.status = status;
        this.type = type;
        this.allow = allow;
        this.small = small;
        this.file = file;
        this.length = length;
    }

    static HttpResponse bytes(String type, byte[] body) {
        return new HttpResponse(200, type, null, body, null, body.length);
    }

    static HttpResponse file(String type, FileChannel file) throws IOException {
        return new HttpResponse(200, type, null, new byte[0], file, file.size());
    }

    static HttpResponse error(int status, String allow) {
        byte[] text = (status + " " + REASONS.get(status) + "\n")
                .getBytes(StandardCharsets.US_ASCII);
        return new HttpResponse(status, "text/plain; charset=utf-8", allow, text,
                null, text.length);
    }

    /** The same head without the content, for HEAD. */
    HttpResponse headOnly() throws IOException {
        close();
        return new HttpResponse(status, type, allow, new byte[0], null, length);
    }

    /** The head and the small body in one buffer, so that they need one write. */
    ByteBuffer start(boolean last) {
        byte[] head = ("HTTP/1.1 " + status + " " + REASONS.get(status) + "\r\n"
                + "Date: " + DATE.format(Instant.now()) + "\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + length + "\r\n"
                + "X-Content-Type-Options: nosniff\r\n"
                + (allow == null ? "" : "Allow: " + allow + "\r\n")
                + (last ? "Connection: close\r\n" : "")
                + "\r\n").getBytes(StandardCharsets.US_ASCII);
        return ByteBuffer.allocate(head.length + small.length)
                .put(head).put(small).flip();
    }

    /** The client gets 5 seconds, and more for a file: at least 100 kB per second. */
    long budgetNanos() {
        return TimeUnit.SECONDS.toNanos(5)
                + (file == null ? 0 : TimeUnit.MILLISECONDS.toNanos(length / 100));
    }

    @Override
    public void close() throws IOException {
        if (file != null) {
            file.close();
        }
    }
}
