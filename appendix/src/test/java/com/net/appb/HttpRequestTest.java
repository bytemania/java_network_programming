package com.net.appb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class HttpRequestTest {

    private static ByteBuffer bytes(String text) {
        return ByteBuffer.wrap(text.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static HttpRequest parse(String text) throws HttpRequest.Rejected {
        return HttpRequest.parse(bytes(text));
    }

    private static int statusOf(String text) {
        return assertThatThrownBy(() -> parse(text))
                .isInstanceOf(HttpRequest.Rejected.class)
                .actual() instanceof HttpRequest.Rejected r ? r.status : -1;
    }

    @Test
    void aCompleteRequestIsParsedAndItsBytesAreConsumed() throws Exception {
        ByteBuffer in = bytes("GET /a?b=1 HTTP/1.1\r\nHost: example.org\r\n"
                + "Accept: */*\r\n\r\n");
        HttpRequest r = HttpRequest.parse(in);

        assertThat(r.method()).isEqualTo("GET");
        assertThat(r.target()).isEqualTo("/a?b=1");
        assertThat(r.minor()).isEqualTo(1);
        assertThat(r.headers()).containsEntry("host", "example.org")
                .containsEntry("accept", "*/*");
        assertThat(r.body()).isEmpty();
        assertThat(in.hasRemaining()).isFalse();
    }

    @Test
    void anIncompleteRequestReturnsNullAndConsumesNothing() throws Exception {
        String whole = "POST /echo HTTP/1.1\r\nHost: a\r\nContent-Length: 5\r\n\r\nhello";
        for (int cut = 0; cut < whole.length(); cut++) {
            ByteBuffer in = bytes(whole.substring(0, cut));
            assertThat(HttpRequest.parse(in)).as("cut at %d", cut).isNull();
            assertThat(in.position()).isZero();
        }
        assertThat(parse(whole).body()).isEqualTo("hello".getBytes());
    }

    @Test
    void pipelinedRequestsAreTakenOneAtATime() throws Exception {
        ByteBuffer in = bytes("GET /1 HTTP/1.1\r\nHost: a\r\n\r\n"
                + "POST /2 HTTP/1.1\r\nHost: a\r\nContent-Length: 2\r\n\r\nok"
                + "GET /3 HTTP/1.1\r\nHost: a\r\n\r\n");
        assertThat(HttpRequest.parse(in).target()).isEqualTo("/1");
        HttpRequest second = HttpRequest.parse(in);
        assertThat(second.target()).isEqualTo("/2");
        assertThat(second.body()).isEqualTo("ok".getBytes());
        assertThat(HttpRequest.parse(in).target()).isEqualTo("/3");
        assertThat(in.hasRemaining()).isFalse();
    }

    @Test
    void emptyLinesBeforeARequestAreSkipped() throws Exception {
        assertThat(parse("\r\n\r\nGET / HTTP/1.1\r\nHost: a\r\n\r\n").target()).isEqualTo("/");
    }

    @Test
    void namesAreLowerCasedValuesStrippedAndRepeatedFieldsJoined() throws Exception {
        HttpRequest r = parse("GET / HTTP/1.1\r\nHost: a\r\nX-Tag:   one  \r\n"
                + "x-tag: two\r\n\r\n");
        assertThat(r.headers()).containsEntry("x-tag", "one, two");
    }

    @Test
    void highBytesAreAcceptedAsLatin1() throws Exception {
        ByteBuffer in = ByteBuffer.wrap(new byte[0]);
        byte[] head = "GET / HTTP/1.1\r\nHost: a\r\nX: ".getBytes(StandardCharsets.ISO_8859_1);
        byte[] tail = {(byte) 0xE9, '\r', '\n', '\r', '\n'};
        in = ByteBuffer.allocate(head.length + tail.length).put(head).put(tail).flip();
        assertThat(HttpRequest.parse(in).headers().get("x")).isEqualTo("\u00e9");
    }

    @Test
    void keepAliveFollowsTheVersionAndTheConnectionField() throws Exception {
        assertThat(parse("GET / HTTP/1.1\r\nHost: a\r\n\r\n").keepAlive()).isTrue();
        assertThat(parse("GET / HTTP/1.0\r\n\r\n").keepAlive()).isFalse();
        assertThat(parse("GET / HTTP/1.1\r\nHost: a\r\nConnection: close\r\n\r\n")
                .keepAlive()).isFalse();
        assertThat(parse("GET / HTTP/1.1\r\nHost: a\r\nConnection: keep-alive, Close\r\n\r\n")
                .keepAlive()).isFalse();
        assertThat(parse("GET / HTTP/1.1\r\nHost: a\r\nConnection: closer\r\n\r\n")
                .keepAlive()).isTrue();
    }

    @Test
    void http10DoesNotNeedAHostButHttp11Does() throws Exception {
        assertThat(parse("GET / HTTP/1.0\r\n\r\n").minor()).isZero();
        assertThat(statusOf("GET / HTTP/1.1\r\n\r\n")).isEqualTo(400);
    }

    static Stream<Arguments> refused() {
        String get = "GET / HTTP/1.1\r\nHost: a\r\n";
        String post = "POST /echo HTTP/1.1\r\nHost: a\r\n";
        return Stream.of(
                Arguments.of("two Hosts", get + "Host: b\r\n\r\n", 400),
                Arguments.of("space before the colon", get + "Content-Length : 0\r\n\r\n", 400),
                Arguments.of("lone LF", "GET / HTTP/1.1\nHost: a\n\n", 400),
                Arguments.of("lone CR", "GET / HTTP/1.1\r\nHost: a\rX: b\r\n\r\n", 400),
                Arguments.of("control character", get + "X: a\u0001b\r\n\r\n", 400),
                Arguments.of("NUL", get + "X: a\u0000b\r\n\r\n", 400),
                Arguments.of("length and chunked",
                        post + "Content-Length: 5\r\nTransfer-Encoding: chunked\r\n\r\n", 400),
                Arguments.of("two different lengths",
                        post + "Content-Length: 5\r\nContent-Length: 5\r\n\r\nhello", 400),
                Arguments.of("signed length", post + "Content-Length: +5\r\n\r\nhello", 400),
                Arguments.of("negative length", post + "Content-Length: -1\r\n\r\n", 400),
                Arguments.of("chunked alone", post + "Transfer-Encoding: chunked\r\n\r\n", 411),
                Arguments.of("body above the limit", post + "Content-Length: 1000000\r\n\r\n", 413),
                Arguments.of("a length of ten digits",
                        post + "Content-Length: 0000000005\r\n\r\n", 413),
                Arguments.of("Expect", post + "Content-Length: 1\r\nExpect: 100-continue\r\n\r\nx", 417),
                Arguments.of("target of 9000 bytes",
                        "GET /" + "x".repeat(9_000) + " HTTP/1.1\r\nHost: a\r\n\r\n", 414),
                Arguments.of("head of 20 kB", get + "X: " + "x".repeat(20_000) + "\r\n\r\n", 431),
                Arguments.of("HTTP/3.0", "GET / HTTP/3.0\r\nHost: a\r\n\r\n", 505),
                Arguments.of("two words", "GET /\r\nHost: a\r\n\r\n", 400),
                Arguments.of("four words", "GET / x HTTP/1.1\r\nHost: a\r\n\r\n", 400),
                Arguments.of("bad method", "G@T / HTTP/1.1\r\nHost: a\r\n\r\n", 400),
                Arguments.of("bad version", "GET / HTTP/one\r\nHost: a\r\n\r\n", 400),
                Arguments.of("empty target", "GET  HTTP/1.1\r\nHost: a\r\n\r\n", 400),
                Arguments.of("field without colon", get + "oops\r\n\r\n", 400),
                Arguments.of("bad Host", "GET / HTTP/1.1\r\nHost: a b\r\n\r\n", 400));
    }

    @ParameterizedTest(name = "{0} gives {2}")
    @MethodSource("refused")
    void whatIsAmbiguousOrTooBigIsRefused(String name, String request, int status) {
        assertThat(statusOf(request)).isEqualTo(status);
    }

    @Test
    void theLimitsAreCheckedBeforeTheBytesArePresent() {
        // 9000 bytes without a line end: refused at once, without waiting for more
        assertThat(statusOf("GET /" + "x".repeat(9_000))).isEqualTo(414);
        // a body of 1 MB is refused after its head, not after a megabyte
        assertThat(statusOf("POST / HTTP/1.1\r\nHost: a\r\nContent-Length: 1000000\r\n\r\n"))
                .isEqualTo(413);
    }

    @Test
    void aLineOf8000BytesIsStillAccepted() throws Exception {
        String target = "/" + "x".repeat(HttpRequest.MAX_LINE - 100);
        assertThat(parse("GET " + target + " HTTP/1.1\r\nHost: a\r\n\r\n").target())
                .isEqualTo(target);
    }
}
