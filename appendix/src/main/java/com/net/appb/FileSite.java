package com.net.appb;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

/** What the server offers: the files below one folder, and POST /echo. */
final class FileSite {

    private static final Map<String, String> TYPES = Map.of(
            "html", "text/html; charset=utf-8", "txt", "text/plain; charset=utf-8",
            "css", "text/css", "js", "text/javascript", "png", "image/png");

    private final Path root;

    FileSite(Path root) throws IOException {
        this.root = root.toRealPath();
    }

    /** A folder with one page, for running a server without arguments. */
    static Path demoFolder() throws IOException {
        Path folder = Files.createTempDirectory("www");
        Files.writeString(folder.resolve("index.html"), "<h1>Hello</h1>\n");
        folder.toFile().deleteOnExit();
        folder.resolve("index.html").toFile().deleteOnExit();
        return folder;
    }

    HttpResponse answer(HttpRequest request) throws HttpRequest.Rejected {
        try {
            HttpResponse response = route(request);
            return request.method().equals("HEAD") ? response.headOnly() : response;
        } catch (IOException e) {
            return HttpResponse.error(500, null);
        }
    }

    private HttpResponse route(HttpRequest request)
            throws IOException, HttpRequest.Rejected {
        String method = request.method();
        if (!Set.of("GET", "HEAD", "POST").contains(method)) {
            return HttpResponse.error(501, null);
        }
        String path = path(request.target());
        if (path.equals("/echo")) {
            return method.equals("POST")
                    ? HttpResponse.bytes("application/octet-stream", request.body())
                    : HttpResponse.error(405, "POST");
        }
        if (method.equals("POST")) {
            return HttpResponse.error(405, "GET, HEAD");
        }
        Path file = find(path);
        return file == null ? HttpResponse.error(404, null)
                : HttpResponse.file(type(file), FileChannel.open(file));
    }

    /** The decoded path of the target; the query is ignored. */
    private static String path(String target) throws HttpRequest.Rejected {
        try {
            URI uri = new URI(target.startsWith("/") ? "http://a" + target : target);
            HttpRequest.require("http".equalsIgnoreCase(uri.getScheme())
                    && uri.getPath() != null && uri.getRawFragment() == null, 400);
            return uri.getPath().isEmpty() ? "/" : uri.getPath();
        } catch (URISyntaxException e) {
            throw new HttpRequest.Rejected(400);
        }
    }

    /** The file for a path, or null. Nothing outside the root is ever returned. */
    private Path find(String path) throws IOException {
        try {
            Path file = root.resolve(path.substring(1)).normalize();
            if (!file.startsWith(root)) {
                return null;                     // ../ or an absolute path
            }
            for (Path name : root.relativize(file)) {
                if (name.toString().startsWith(".")) {
                    return null;                 // .git, .env and the like
                }
            }
            if (Files.isDirectory(file)) {
                file = file.resolve("index.html");
            }
            if (!Files.isRegularFile(file) || !Files.isReadable(file)) {
                return null;
            }
            file = file.toRealPath();            // follows symbolic links
            return file.startsWith(root) ? file : null;
        } catch (InvalidPathException e) {
            return null;                         // for example a zero byte
        }
    }

    private static String type(Path file) {
        String name = file.getFileName().toString();
        return TYPES.getOrDefault(name.substring(name.lastIndexOf('.') + 1),
                "application/octet-stream");
    }
}
