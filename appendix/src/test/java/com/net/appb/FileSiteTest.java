package com.net.appb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FileSiteTest {

    @TempDir
    Path base;
    Path root;
    FileSite site;

    @BeforeEach
    void setUp() throws IOException {
        root = Files.createDirectory(base.resolve("root"));
        Files.writeString(base.resolve("secret.txt"), "outside");
        Files.writeString(root.resolve("index.html"), "<h1>Hello</h1>\n");
        Files.writeString(root.resolve("a.txt"), "text");
        Files.writeString(root.resolve("data.bin"), "bin");
        Files.writeString(root.resolve(".env"), "PASSWORD=x");
        Files.createDirectory(root.resolve("empty"));
        Files.createDirectory(root.resolve("sub"));
        Files.writeString(root.resolve("sub").resolve("index.html"), "sub page");
        Files.createSymbolicLink(root.resolve("link"), base.resolve("secret.txt"));
        site = new FileSite(root);
    }

    private HttpRequest request(String method, String target, byte[] body) {
        return new HttpRequest(method, target, 1, Map.of("host", "a"), body);
    }

    private HttpResponse get(String target) throws Exception {
        return site.answer(request("GET", target, new byte[0]));
    }

    private static String content(HttpResponse r) throws IOException {
        if (r.file == null) {
            ByteBuffer b = r.start(false);
            String all = new String(b.array(), 0, b.limit(), StandardCharsets.ISO_8859_1);
            return all.substring(all.indexOf("\r\n\r\n") + 4);
        }
        ByteBuffer b = ByteBuffer.allocate((int) r.length);
        r.file.read(b);
        return new String(b.array(), StandardCharsets.UTF_8);
    }

    @Test
    void theRootAndDirectoriesServeTheirIndexPage() throws Exception {
        try (HttpResponse r = get("/")) {
            assertThat(r.status).isEqualTo(200);
            assertThat(content(r)).isEqualTo("<h1>Hello</h1>\n");
        }
        try (HttpResponse r = get("/sub")) {
            assertThat(content(r)).isEqualTo("sub page");
        }
    }

    @Test
    void aQueryIsIgnoredAndAnAbsoluteUrlIsAccepted() throws Exception {
        try (HttpResponse r = get("/a.txt?x=1")) {
            assertThat(content(r)).isEqualTo("text");
        }
        try (HttpResponse r = get("http://a/a.txt")) {
            assertThat(content(r)).isEqualTo("text");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/none", "/../secret.txt", "/%2e%2e/secret.txt",
        "/%2E%2E/secret.txt", "/sub/../../secret.txt", "//etc/passwd", "/link", "/.env",
        "/./.env", "/%2eenv", "/empty", "/a%00b", "/sub/%2e%2e/%2e%2e/secret.txt"})
    void everythingOutsideOrHiddenIsNotFound(String target) throws Exception {
        try (HttpResponse r = get(target)) {
            assertThat(r.status).isEqualTo(404);
            assertThat(content(r)).isEqualTo("404 Not Found\n");   // reveals nothing
        }
    }

    @Test
    void contentTypesFollowTheExtension() throws Exception {
        try (HttpResponse r = get("/a.txt")) {
            assertThat(r.start(false).array()).asString(StandardCharsets.ISO_8859_1)
                    .contains("Content-Type: text/plain; charset=utf-8");
        }
        try (HttpResponse r = get("/data.bin")) {
            assertThat(r.start(false).array()).asString(StandardCharsets.ISO_8859_1)
                    .contains("Content-Type: application/octet-stream");
        }
        try (HttpResponse r = get("/")) {
            assertThat(r.start(false).array()).asString(StandardCharsets.ISO_8859_1)
                    .contains("Content-Type: text/html; charset=utf-8");
        }
    }

    @Test
    void postEchoReturnsTheBody() throws Exception {
        try (HttpResponse r = site.answer(request("POST", "/echo", "hello".getBytes()))) {
            assertThat(r.status).isEqualTo(200);
            assertThat(content(r)).isEqualTo("hello");
        }
    }

    @Test
    void methodsAreChecked() throws Exception {
        try (HttpResponse r = get("/echo")) {
            assertThat(r.status).isEqualTo(405);
            assertThat(new String(r.start(false).array(), StandardCharsets.ISO_8859_1))
                    .contains("Allow: POST");
        }
        try (HttpResponse r = site.answer(request("POST", "/a.txt", new byte[0]))) {
            assertThat(r.status).isEqualTo(405);
            assertThat(new String(r.start(false).array(), StandardCharsets.ISO_8859_1))
                    .contains("Allow: GET, HEAD");
        }
        try (HttpResponse r = site.answer(request("DELETE", "/", new byte[0]))) {
            assertThat(r.status).isEqualTo(501);
        }
    }

    @Test
    void headHasTheLengthButNoContent() throws Exception {
        try (HttpResponse r = site.answer(request("HEAD", "/a.txt", new byte[0]))) {
            assertThat(r.status).isEqualTo(200);
            assertThat(r.length).isEqualTo(4);
            assertThat(r.file).isNull();
            assertThat(content(r)).isEmpty();
        }
    }

    @Test
    void aTargetThatIsNotAPathIsRefused() {
        for (String target : new String[] {"/a#frag", "ftp://a/x", "/a b", "/%zz", "*"}) {
            assertThatThrownBy(() -> get(target)).as(target)
                    .isInstanceOf(HttpRequest.Rejected.class)
                    .satisfies(e -> assertThat(((HttpRequest.Rejected) e).status).isEqualTo(400));
        }
    }

    @Test
    void theDemoFolderHasAPage() throws Exception {
        FileSite demo = new FileSite(FileSite.demoFolder());
        try (HttpResponse r = demo.answer(request("GET", "/", new byte[0]))) {
            assertThat(content(r)).isEqualTo("<h1>Hello</h1>\n");
        }
    }
}
