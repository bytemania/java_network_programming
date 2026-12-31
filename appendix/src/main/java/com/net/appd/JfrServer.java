package com.net.appd;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import jdk.jfr.consumer.RecordingFile;

/** A small MCP server: lets an assistant ask questions about one recording. */
public class JfrServer {

    static final String HELLO = "{'protocolVersion':'2025-11-25',"
            + "'capabilities':{'tools':{}},"
            + "'serverInfo':{'name':'jfr','version':'1'}}";
    static final String TOOLS = "{'tools':["
            + tool("long_waits", "Waits longer than a second for a socket, a lock, a "
                    + "queue or the garbage collector, sorted by time. Not in it: "
                    + "threads that still hang, and reads that ended with an error, "
                    + "for example a timeout.") + ","
            + tool("thread_dump", "The last thread dump in the recording, with "
                    + "deadlocks. Virtual threads are not in it.") + "]}";

    static String tool(String name, String description) {
        return "{'name':'" + name + "','description':'" + description
                + "','inputSchema':{'type':'object'}}";
    }

    static void main(String[] args) {
        Path recording = Path.of(args.length > 0 ? args[0] : "last.jfr");
        Scanner in = new Scanner(System.in);
        while (in.hasNextLine()) {
            String line = in.nextLine();
            String id = field(line, "id");
            if (id.isEmpty()) {
                continue;                      // a note, nobody waits for an answer
            }
            String answer = switch (field(line, "method").replace("\"", "")) {
                case "initialize" -> "'result':" + HELLO;
                case "tools/list" -> "'result':" + TOOLS;
                case "tools/call" -> "'result':" + call(line, recording);
                default -> "'error':{'code':-32601,'message':'unknown method'}";
            };
            IO.println("{\"jsonrpc\":\"2.0\",\"id\":" + id + ","
                    + answer.replace('\'', '"') + "}");
        }
    }

    /** Runs one tool. An error is an answer too, so that nobody waits for ever. */
    static String call(String line, Path recording) {
        try {
            String text = switch (field(line, "name").replace("\"", "")) {
                case "long_waits" -> longWaits(recording);
                case "thread_dump" -> lastDump(recording);
                default -> throw new IOException("unknown tool");
            };
            return "{'content':[{'type':'text','text':'" + escape(text) + "'}]}";
        } catch (IOException | RuntimeException e) {
            return "{'content':[{'type':'text','text':'" + escape(e.toString())
                    + "'}],'isError':true}";
        }
    }

    static String longWaits(Path recording) throws IOException {
        List<String> waits = HangReport.longWaits(recording);
        return waits.isEmpty()
                ? "The list is empty, but threads may still hang: call thread_dump."
                : String.join("\n", waits);
    }

    static String lastDump(Path recording) throws IOException {
        return RecordingFile.readAllEvents(recording).stream()
                .filter(e -> e.getEventType().getName().equals("jdk.ThreadDump"))
                .reduce((first, second) -> second)
                .map(e -> e.getString("result"))
                .orElse("There is no thread dump in this recording.");
    }

    /** The first value with this name: a number, or a text with its quotes. */
    static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\" *: *(\\d+|\"[^\"]*\")")
                .matcher(json);
        return m.find() ? m.group(1) : "";
    }

    /** Quotes, line ends and foreign letters become backslash-u codes. */
    static String escape(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            boolean plain = c >= ' ' && c <= '~' && "\"'\\".indexOf(c) < 0;
            out.append(plain ? String.valueOf(c) : "\\u%04x".formatted((int) c));
        }
        return out.toString();
    }
}
