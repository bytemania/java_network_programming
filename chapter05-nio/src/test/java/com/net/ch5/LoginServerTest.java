package com.net.ch5;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class LoginServerTest {

    private static byte[] login(String password) {
        byte[] p = password.getBytes();
        byte[] request = new byte[1 + p.length];
        request[0] = (byte) p.length;
        System.arraycopy(p, 0, request, 1, p.length);
        return request;
    }

    private static int ask(LoginServer server, byte[] request) throws IOException {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), server.port())) {
            s.setSoTimeout(10_000);
            s.getOutputStream().write(request);
            return s.getInputStream().read();
        }
    }

    private static LoginServer started(ThreadPoolExecutor workers) throws IOException {
        LoginServer server = new LoginServer(workers);
        Thread.ofPlatform().daemon().start(server);
        return server;
    }

    @Test
    void argon2IsDeterministicForOneSaltAndDifferentForOtherPasswords() {
        assertThat(LoginServer.argon2("a".getBytes())).hasSize(32)
                .isEqualTo(LoginServer.argon2("a".getBytes()))
                .isNotEqualTo(LoginServer.argon2("b".getBytes()));
        assertThat(LoginServer.check("correct horse".getBytes())).isEqualTo('y');
        assertThat(LoginServer.check("wrong horse".getBytes())).isEqualTo('n');
    }

    @Test
    void protocolOnTheLoop() throws Exception {
        try (LoginServer server = started(null)) {
            assertThat(ask(server, new byte[] {0})).isEqualTo('p');
            assertThat(ask(server, login("correct horse"))).isEqualTo('y');
            assertThat(ask(server, login("battery staple"))).isEqualTo('n');
        }
    }

    @Test
    void protocolOnWorkersGivesTheSameAnswers() throws Exception {
        try (ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(100));
                LoginServer server = started(pool)) {
            assertThat(ask(server, new byte[] {0})).isEqualTo('p');
            assertThat(ask(server, login("correct horse"))).isEqualTo('y');
            assertThat(ask(server, login("battery staple"))).isEqualTo('n');
        }
    }

    @Test
    void theWorkerAnswerReachesTheClientWithoutOtherTraffic() throws Exception {
        // without wakeup() the answer would wait in select until someone else sends something
        try (ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(10));
                LoginServer server = started(pool)) {
            long t0 = System.nanoTime();
            assertThat(ask(server, login("correct horse"))).isEqualTo('y');
            assertThat((System.nanoTime() - t0) / 1_000_000).isLessThan(5_000);
        }
    }

    @Test
    void aFullQueueAnswersBusy() throws Exception {
        try (ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(1));
                LoginServer server = started(pool)) {
            List<Thread> threads = new ArrayList<>();
            List<Integer> answers = java.util.Collections.synchronizedList(new ArrayList<>());
            for (int i = 0; i < 8; i++) {
                threads.add(Thread.ofVirtual().start(() -> {
                    try {
                        answers.add(ask(server, login("correct horse")));
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                }));
            }
            for (Thread t : threads) {
                t.join();
            }
            assertThat(answers).hasSize(8).containsOnly((int) 'y', (int) 'b').contains((int) 'b');
            assertThat(answers).contains((int) 'y');
        }
    }

    @Test
    void aRequestThatDoesNotWaitForItsAnswerIsClosed() throws Exception {
        try (LoginServer server = started(null);
                Socket s = new Socket(InetAddress.getLoopbackAddress(), server.port())) {
            s.setSoTimeout(10_000);
            s.getOutputStream().write(new byte[] {0, 0});     // two pings in one write
            assertThat(s.getInputStream().read()).isEqualTo(-1);
        }
    }

    @Test
    void checkingOnTheLoopDelaysEveryoneElseWorkersDoNot() throws Exception {
        List<String> lines = new ArrayList<>();
        List<LoginServer.Measurement> m = LoginServer.runAll(1_000, lines::add);

        LoginServer.Measurement none = m.get(0);
        LoginServer.Measurement onLoop = m.get(1);
        LoginServer.Measurement workers = m.get(2);
        assertThat(lines).hasSize(3);
        assertThat(onLoop.medianMillis()).isGreaterThan(none.medianMillis() * 10);
        assertThat(onLoop.medianMillis()).isGreaterThan(workers.medianMillis() * 5);
        assertThat(workers.medianMillis()).isLessThan(onLoop.medianMillis() / 5);
        assertThat(workers.logins()).isPositive();
    }
}
