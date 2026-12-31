package com.net.appd;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import jdk.jfr.consumer.EventStream;

/** Reads the repository of a program that was killed, and saves its last dump. */
public class Rescue {

    static void main(String[] args) throws Exception {
        if (args.length == 0) {                      // a demo: record, kill, rescue
            Path box = Files.createTempDirectory("box");
            Path last = Files.createTempFile("last", ".txt");
            try {
                main(new String[] {killedShop(box).toString(), last.toString()});
            } finally {
                delete(box);                         // it holds the environment
                Files.delete(last);
            }
            return;
        }
        AtomicInteger events = new AtomicInteger();
        AtomicReference<String> dump = new AtomicReference<>("none");
        try (EventStream stream = EventStream.openRepository(Path.of(args[0]))) {
            stream.setStartTime(Instant.EPOCH);              // from the beginning
            stream.onEvent(e -> events.incrementAndGet());
            stream.onEvent("jdk.ThreadDump", e -> dump.set(e.getString("result")));
            stream.startAsync();
            int before;
            do {                                             // until nothing comes
                before = events.get();
                stream.awaitTermination(Duration.ofSeconds(5));
            } while (events.get() > before);
        }
        Files.writeString(Path.of(args[1]), dump.get());
        IO.println(events + " events, last dump: "
                + dump.get().lines().count() + " lines");
    }

    /** Runs MoodyShop with its repository in box, and kills it after six seconds. */
    static Path killedShop(Path box) throws Exception {
        Process shop = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-XX:StartFlightRecording:thread-dump=1s",
                "-XX:FlightRecorderOptions:repository=" + box,
                "-cp", System.getProperty("java.class.path"), MoodyShop.class.getName())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try {
            Thread.sleep(6_000);
        } finally {
            shop.destroyForcibly().waitFor();        // like kill -9
        }
        try (Stream<Path> repositories = Files.list(box)) {
            return repositories.filter(Files::isDirectory).findFirst().orElseThrow();
        }
    }

    private static void delete(Path directory) throws IOException {
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
