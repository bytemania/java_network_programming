package com.net.ch9;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/** Starts the shop as a process of its own, and asks it for dumps with jcmd. */
@Timeout(60)
class HungShopTest {

    private static Process shop;

    @BeforeAll
    static void startShop() throws IOException {
        shop = new ProcessBuilder(tool("java"), "-cp",
                System.getProperty("java.class.path"), HungShop.class.getName())
                .redirectErrorStream(true).start();
        assertThat(shop.inputReader().readLine()).isEqualTo("process " + shop.pid());
    }

    @AfterAll
    static void stopShop() throws InterruptedException {
        if (shop != null) {
            shop.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void theDumpShowsTheLocksAndTheDeadlock() throws Exception {
        String dump = jcmd("Thread.print");
        while (!dump.contains("Found one Java-level deadlock")) {    // not there yet
            Thread.sleep(200);
            dump = jcmd("Thread.print");
        }

        assertThat(thread(dump, "order-1")).contains(
                "RUNNABLE", "HungShop.askPrice", "- locked", "HungShop$Stock");
        for (String waiting : new String[] {"order-2", "order-3"}) {
            assertThat(thread(dump, waiting)).contains(
                    "BLOCKED", "- waiting to lock", "HungShop$Stock");
        }
        assertThat(thread(dump, "refund")).contains("BLOCKED", "HungShop.book");
        assertThat(thread(dump, "invoice")).contains("BLOCKED", "HungShop.book");
        assertThat(thread(dump, "report")).contains("RUNNABLE", "HungShop.count");
        assertThat(thread(dump, "mailer")).contains("WAITING", "LinkedBlockingQueue.take");
        assertThat(dump).doesNotContain("\"order-4\"");              // it is virtual
    }

    @Test
    void onlyTheOtherKindOfDumpShowsTheVirtualThread(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("threads.txt");
        String dump = "";
        while (!dump.contains("HungShop.askPrice(HungShop.java:62)\n")
                || !dump.contains("\"order-4\" virtual WAITING")) {
            Thread.sleep(200);
            jcmd("Thread.dump_to_file", "-overwrite", file.toString());
            dump = Files.readString(file);
        }
    }

    /** The paragraph of one thread. */
    private static String thread(String dump, String name) {
        return Arrays.stream(dump.split("\n\n"))
                .filter(part -> part.startsWith('"' + name + '"'))
                .findFirst().orElseThrow(() -> new AssertionError("no thread " + name));
    }

    private static String jcmd(String... command) throws Exception {
        var arguments = new ArrayList<String>();
        arguments.add(tool("jcmd"));
        arguments.add(Long.toString(shop.pid()));
        arguments.addAll(List.of(command));
        Process jcmd = new ProcessBuilder(arguments).redirectErrorStream(true).start();
        String out = new String(jcmd.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(jcmd.waitFor()).as(out).isZero();
        return out;
    }

    private static String tool(String name) {
        return Path.of(System.getProperty("java.home"), "bin", name).toString();
    }
}
