package com.net.ch9;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads two dumps of one program and prints a line for each of our own threads. */
public class DumpReader {

    static final Pattern HEAD = Pattern.compile("^\"(.+)\" #\\d+.* cpu=([\\d.]+)ms");
    static final Pattern STATE = Pattern.compile("Thread\\.State: (\\w+)");
    static final Pattern PLACE = Pattern.compile("at com\\.net\\.\\w+\\.(.+\\))");
    static final Pattern WANTS = Pattern.compile("- waiting to lock <(\\w+)>");
    static final Pattern HOLDS = Pattern.compile("- locked <(\\w+)>");

    static void main(String[] args) throws IOException, URISyntaxException {
        // Without arguments: two dumps of HungShop, ten seconds apart
        Map<String, String> before = threads(
                args.length > 0 ? Path.of(args[0]) : sample("sample-dump1.txt"));
        Map<String, String> after = threads(
                args.length > 0 ? Path.of(args[1]) : sample("sample-dump3.txt"));

        Map<String, String> owner = new HashMap<>();         // address -> thread
        after.forEach((name, text) -> {
            Matcher m = HOLDS.matcher(text);
            while (m.find()) {
                if (!givenBack(text, m.group(1))) {
                    owner.put(m.group(1), name);
                }
            }
        });

        after.forEach((name, text) -> {
            double ms = cpu(text) - cpu(before.getOrDefault(name, text));
            String wants = find(WANTS, text);
            IO.println("%-8s %-13s cpu +%5.0f ms  %s%s".formatted(name,
                    find(STATE, text), ms, find(PLACE, text),
                    wants.isEmpty() ? "" : "  <- " + owner.get(wants)));
        });
    }

    /** A dump file that comes with the program. */
    static Path sample(String name) throws URISyntaxException {
        return Path.of(DumpReader.class.getResource(name).toURI());
    }

    /** The threads that are in our own code: name -> their part of the file. */
    static Map<String, String> threads(Path dump) throws IOException {
        Map<String, String> result = new LinkedHashMap<>();
        for (String part : Files.readString(dump).split("\n\n")) {
            Matcher head = HEAD.matcher(part);
            if (head.find() && PLACE.matcher(part).find()) {
                result.put(head.group(1), part);
            }
        }
        return result;
    }

    /** A thread in wait() still shows "locked", but it has given the lock back. */
    static boolean givenBack(String text, String lock) {
        return text.contains("- waiting on <" + lock)
                || text.contains("- waiting to re-lock in wait() <" + lock);
    }

    static double cpu(String text) {
        Matcher m = HEAD.matcher(text);
        return m.find() ? Double.parseDouble(m.group(2)) : 0;
    }

    static String find(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        return m.find() ? m.group(1) : "";
    }
}
