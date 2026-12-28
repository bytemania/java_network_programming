package com.net.ch7;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;

/** Runs one server design in a process of its own, and reports what it uses. */
final class Server {

    /**
     * Arguments: the design ({@code platform}, {@code virtual} or a number of event loops) and
     * the microseconds of work for each message.
     */
    static void main(String[] args) throws Exception {
        String design = args.length > 0 ? args[0] : "virtual";
        long micros = args.length > 1 ? Long.parseLong(args[1]) : 0;
        Runnable work = () -> compute(micros);
        int port = switch (design) {
            case "platform" -> new BlockingEcho(Thread.ofPlatform().factory(), work)
                    .listener.getLocalPort();
            case "virtual" -> new BlockingEcho(Thread.ofVirtual().factory(), work)
                    .listener.getLocalPort();
            default -> new LoopEcho(Integer.parseInt(design), work)
                    .listener.socket().getLocalPort();
        };
        IO.println(port);

        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        while (in.readLine() != null) {          // every line asks for a report
            System.gc();
            long pid = ProcessHandle.current().pid();
            Process ps = new ProcessBuilder("ps", "-o", "rss=", "-p", "" + pid)
                    .start();
            IO.println(ps.inputReader().readLine().trim() + " "
                    + ManagementFactory.getThreadMXBean().getThreadCount());
        }
        System.exit(0);                          // the parent process has ended
    }

    /** Keeps a processor core busy. */
    static void compute(long micros) {
        long end = System.nanoTime() + micros * 1_000;
        while (System.nanoTime() < end) {
            Thread.onSpinWait();
        }
    }

    /** Starts this program again as a new process. */
    static Process start(String design, int micros) throws Exception {
        return new ProcessBuilder(System.getProperty("java.home") + "/bin/java",
                "-Xlog:disable", "-cp", System.getProperty("java.class.path"),
                "com.net.ch7.Server", design, "" + micros).start();
    }
}
