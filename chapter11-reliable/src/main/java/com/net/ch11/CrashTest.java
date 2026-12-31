package com.net.ch11;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Lets the desk crash in three places. The client asks again after each crash. */
public class CrashTest {

    static void main() throws Exception {
        for (String crash : new String[] {"before", "half", "after"}) {
            Path file = Files.createTempFile("desk", ".journal");
            IO.println("crash: " + crash);
            tryToPay(file, crash);                   // this desk crashes
            tryToPay(file, "never");                 // the next one does not
            try (Journal journal = new Journal(file)) {
                IO.println("  in the file: " + journal.readAll());
            }
            Files.delete(file);
        }
    }

    /** Starts a desk that crashes there (or never), pays once, and ends the desk. */
    static void tryToPay(Path file, String crash) throws Exception {
        Process desk = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"),
                JournalDesk.class.getName(), file.toString(), crash)
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try (BufferedReader out = desk.inputReader()) {
            String[] line = out.readLine().split(" ", 2);
            IO.println("  desk starts, and remembers " + line[1]);
            int port = Integer.parseInt(line[0]);
            long receipt = UnknownResult.pay(port, 1001, 320, 2_000);
            IO.println("  client: receipt " + receipt);
        } catch (IOException e) {
            IO.println("  client: " + e);
        } finally {
            desk.destroyForcibly().waitFor();
        }
    }
}
