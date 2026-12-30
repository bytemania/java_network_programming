package com.net.ch9;

import java.nio.file.Files;
import java.nio.file.Path;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;

/** An event of our own: one request, with its name and its result. */
@Name("shop.Request")
@Label("Request")
public class RequestEvent extends Event {

    @Label("Question")
    String question;

    @Label("Result")
    String result;

    static void main() throws Exception {
        Path file = Files.createTempDirectory("jfr").resolve("shop.jfr");
        try (Recording recording = new Recording()) {
            recording.start();
            handle("price of tea", 5);
            handle("price of gold", 120);
            recording.stop();
            recording.dump(file);
        }
        for (RecordedEvent e : RecordingFile.readAllEvents(file)) {
            if (e.getEventType().getName().equals("shop.Request")) {
                IO.println("%4d ms  %-14s %s".formatted(e.getDuration().toMillis(),
                        e.getString("question"), e.getString("result")));
            }
        }
    }

    /** Does the work of one request inside an event. */
    static void handle(String question, int millis) throws InterruptedException {
        RequestEvent event = new RequestEvent();
        event.begin();
        Thread.sleep(millis);                    // the work
        event.question = question;
        event.result = millis < 100 ? "ok" : "slow supplier";
        event.commit();
    }
}
