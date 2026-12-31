package com.net.appd;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import jdk.jfr.Configuration;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedClass;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedThread;
import jdk.jfr.consumer.RecordingFile;

/** Prints everything in a recording that took longer than a second. */
public class HangReport {

    static void main(String[] args) throws Exception {
        Path recording = args.length > 0 ? Path.of(args[0]) : demoRecording();
        longWaits(recording).forEach(IO::println);
    }

    static List<String> longWaits(Path recording) throws IOException {
        return RecordingFile.readAllEvents(recording).stream()
                .filter(e -> e.getDuration().compareTo(Duration.ofSeconds(1)) > 0)
                .filter(e -> !why(e).isEmpty())
                .sorted(Comparator.comparing(RecordedEvent::getStartTime))
                .map(e -> "%s  %5d ms  %-8s %s".formatted(
                        LocalTime.ofInstant(e.getStartTime(), ZoneOffset.UTC)
                                .toString().substring(0, 12),
                        e.getDuration().toMillis(), name(e.getThread()), why(e)))
                .toList();
    }

    /** What the thread waited for, or an empty text if we do not care. */
    static String why(RecordedEvent e) {
        return switch (e.getEventType().getName()) {
            case "jdk.SocketRead" -> "reads from port " + e.getInt("port");
            case "jdk.JavaMonitorEnter" -> "waits for " + type(e, "monitorClass")
                    + ", owner " + name(e.getValue("previousOwner"));
            case "jdk.ThreadPark" -> "waits for " + type(e, "parkedClass");
            case "jdk.GCPhasePause" -> "garbage collection";
            default -> "";
        };
    }

    /** The class of a lock or a queue, without its package. */
    static String type(RecordedEvent e, String field) {
        RecordedClass type = e.getValue(field);
        return type == null ? "something" : type.getName().replaceAll(".*\\.", "");
    }

    static String name(RecordedThread thread) {
        return thread == null ? "JVM" : thread.getJavaName();
    }

    /** Without arguments: records MoodyShop for its twelve seconds. */
    static Path demoRecording() throws Exception {
        Path file = Files.createTempFile("moody", ".jfr");
        file.toFile().deleteOnExit();                // it holds the environment
        try (Recording recording =
                     new Recording(Configuration.getConfiguration("default"))) {
            recording.start();
            MoodyShop.main(new String[0]);
            recording.stop();
            recording.dump(file);
        }
        return file;
    }
}
