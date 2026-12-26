package com.net.ch5;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The three key sets, level triggering, wakeup, and the descriptors underneath. */
public class SelectorKeys {

    /** One line of the table: what the selection returned and what the key says. */
    record Step(String what, int returned, int selectedKeys, String ready) { }

    /** The kernel queues and pipes of this process, as counted by lsof. */
    record Descriptors(boolean available, long queues, long pipes) {
        @Override
        public String toString() {
            return available ? queues + " KQUEUE and " + pipes + " PIPE" : "lsof unavailable";
        }
    }

    record Findings(String selector, Descriptors before, Descriptors after,
            List<Step> steps, long repeatedSelectMillis,
            boolean validAfterCancel, int keysAfterCancel,
            boolean validAfterSelect, int keysAfterSelect) {

        Step step(String what) {
            return steps.stream().filter(s -> s.what().equals(what)).findFirst().orElseThrow();
        }
    }

    static void main() throws Exception {
        run(IO::println);
    }

    static Findings run(Consumer<String> log) throws Exception {
        Descriptors before = descriptors();
        List<Step> steps = new ArrayList<>();
        try (Selector selector = Selector.open();
                ServerSocketChannel listener = ServerSocketChannel.open()
                    .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
                SocketChannel client = SocketChannel.open(listener.getLocalAddress());
                SocketChannel server = listener.accept()) {
            String name = selector.getClass().getSimpleName()
                    + " from " + selector.provider().getClass().getSimpleName();
            log.accept("selector:  " + name);
            Descriptors after = descriptors();
            log.accept("lsof:      " + before + " before, " + after + " after");

            server.configureBlocking(false);
            SelectionKey key = server.register(selector, SelectionKey.OP_READ);
            show(log, steps, "nothing sent", selector.selectNow(), selector, key);

            client.write(ByteBuffer.wrap("abcdef".getBytes()));
            Thread.sleep(50);
            show(log, steps, "6 bytes sent", selector.select(), selector, key);
            long start = System.nanoTime();
            show(log, steps, "again, key not removed", selector.select(1_000), selector, key);
            long took = (System.nanoTime() - start) / 1_000_000;
            log.accept("%-24s that select(1000) took %d ms".formatted("", took));
            selector.selectedKeys().clear();
            show(log, steps, "again, key removed", selector.select(), selector, key);
            selector.selectedKeys().clear();

            server.read(ByteBuffer.allocate(4));
            show(log, steps, "4 of 6 bytes read", selector.select(), selector, key);
            selector.selectedKeys().clear();
            server.read(ByteBuffer.allocate(4));
            show(log, steps, "all bytes read", selector.selectNow(), selector, key);

            key.interestOps(SelectionKey.OP_READ | SelectionKey.OP_WRITE);
            show(log, steps, "OP_WRITE added", selector.selectNow(), selector, key);
            selector.selectedKeys().clear();
            key.interestOpsAnd(~SelectionKey.OP_WRITE);

            Thread.ofPlatform().start(selector::wakeup);
            show(log, steps, "wakeup from a thread", selector.select(), selector, key);
            selector.wakeup();                   // nobody is waiting: remembered
            show(log, steps, "wakeup before select", selector.select(), selector, key);

            key.cancel();
            boolean validAfterCancel = key.isValid();
            int keysAfterCancel = selector.keys().size();
            log.accept("%-24s valid %b, keys %d".formatted("cancelled",
                    validAfterCancel, keysAfterCancel));
            selector.selectNow();
            boolean validAfterSelect = key.isValid();
            int keysAfterSelect = selector.keys().size();
            log.accept("%-24s valid %b, keys %d".formatted("after the next select",
                    validAfterSelect, keysAfterSelect));
            return new Findings(name, before, after, steps, took,
                    validAfterCancel, keysAfterCancel, validAfterSelect, keysAfterSelect);
        }
    }

    static void show(Consumer<String> log, List<Step> steps, String what, int returned,
            Selector selector, SelectionKey key) {
        Step step = new Step(what, returned, selector.selectedKeys().size(),
                names(key.readyOps()));
        steps.add(step);
        log.accept("%-24s returned %d, selected keys %d, ready %s".formatted(what,
                step.returned(), step.selectedKeys(), step.ready()));
    }

    static String names(int ops) {
        StringBuilder sb = new StringBuilder();
        if ((ops & SelectionKey.OP_READ) != 0) {
            sb.append("R");
        }
        if ((ops & SelectionKey.OP_WRITE) != 0) {
            sb.append("W");
        }
        return sb.isEmpty() ? "-" : sb.toString();
    }

    /**
     * Counts this process's kernel queues and pipes with lsof: KQUEUE and PIPE on macOS,
     * eventpoll and pipe/eventfd on Linux. Reports "unavailable" when lsof is missing.
     */
    static Descriptors descriptors() throws IOException {
        Process p;
        try {
            p = new ProcessBuilder("lsof", "-a", "-p",
                    Long.toString(ProcessHandle.current().pid()), "-d", "0-999")
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        } catch (IOException e) {
            return new Descriptors(false, 0, 0);
        }
        try (InputStream in = p.getInputStream()) {
            String out = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            long queues = out.lines()
                    .filter(l -> l.contains("KQUEUE") || l.contains("eventpoll")).count();
            long pipes = out.lines()
                    .filter(l -> l.contains("PIPE") || l.contains("FIFO")
                            || l.contains("eventfd") || l.contains(" pipe")).count();
            return new Descriptors(true, queues, pipes);
        }
    }
}
