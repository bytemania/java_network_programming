# CLAUDE.md

Code repo for the book *Java Network Programming* (LaTeX notes in `../tex/java_network_programming`, volume 2 of 3). Same technology and layout as `../security` (volume 1).

## Commands

```bash
./gradlew build                          # compile and test all modules
./gradlew :chapter01-network:run         # run a chapter's default main class
./gradlew :chapter01-network:test        # test one chapter
```

There is no separate lint task; `javac` runs with `-Xlint:all`.

## Architecture & Conventions

- **Root project**: parent only (no source, no plugins).
- **Convention plugin**: `build-logic/` provides `study.java-conventions` (`java` + `application`, Java 25 toolchain, Bouncy Castle 1.87 bundle including `bcjmail` for Jakarta Mail, JUnit 5 + AssertJ, `-Xlint:all`). Declare all versions in `gradle/libs.versions.toml` only.
- **One module per chapter**: `chapterNN-<topic>`, package `com.net.ch<N>`, one class per listing from the book.
- **Java 25 style**: adapt listings to Java 25 idioms (`IO.println`, `static void main()` / `static void main(String[] args)`, `List.of`, `.formatted`) while preserving the book's structure and behaviour.
- **Zero-arg defaults**: every runnable class must have sensible defaults (loopback `127.0.0.1`, port `7070`, sample lines) so it runs directly from IntelliJ IDEA or the terminal with no arguments, while still accepting CLI arguments.
- **Shell scripts**: implement each chapter's command-line/tool demos (`nc`, `lsof`, `netstat`/`ss`, etc.) as executable scripts under `chapterNN-<topic>/scripts/` (`#!/usr/bin/env bash`, `set -euo pipefail`, `trap` cleanup, non-conflicting default ports, compiling via `./gradlew :chapterNN-<topic>:classes -q`).
- **Tests**: add JUnit 5 tests with AssertJ (`org.assertj.core.api.Assertions.assertThat`) under `src/test/java` covering core functionality and limits. `./gradlew build` must pass without warnings.
- **Network rule**: Part I chapters use the loopback interface (`127.0.0.1`) only.

## CI

`.github/workflows/ci.yml` runs on pushes to `main`/`master` only, on Intel macOS runners (some programs behave differently on Linux): `./gradlew build`, then every `*/scripts/demo-*.sh` through `.github/scripts/run-demos.sh`, which skips the two Docker demos.

## Adding a chapter

1. Create `chapterNN-<topic>/build.gradle.kts` applying `id("study.java-conventions")` and setting `application.mainClass`.
2. Add `include("chapterNN-<topic>")` to `settings.gradle.kts`.
3. Add Java 25 sources under `src/main/java/com/net/ch<N>`, JUnit 5 + AssertJ tests under `src/test/java/com/net/ch<N>`, and CLI demo scripts under `scripts/`.
4. Update `README.md` and verify with `./gradlew build` and running the scripts.

## Implemented chapters

- `chapter01-network`: Chapter 1 — Getting Started with Network Programming (`com.net.ch1`, 7 classes, 4 demo scripts, JUnit 5 tests).
- `chapter02-addressing`: Chapter 2 — Network Addressing (`com.net.ch2`, 11 classes, 3 demo scripts, JUnit 5 + AssertJ tests).
- `chapter03-tcp`: Chapter 3 — TCP Sockets in Depth (`com.net.ch3`, 14 classes, 14 demo scripts, JUnit 5 + AssertJ tests).
- `chapter04-buffers`: Chapter 4 — Buffers, Streams and Framing (`com.net.ch4`, 12 classes, 12 demo scripts, JUnit 5 + AssertJ tests; `run` and tests use a 256 MiB heap for `LengthFraming` and `DerFraming`).
- `chapter05-nio`: Chapter 5 — NIO Support for Networking (`com.net.ch5`, 12 classes, 11 demo scripts, JUnit 5 + AssertJ tests; `FrameServer` has no script of its own, `FrameClients` drives it).
- `chapter06-clientserver`: Chapter 6 — Client/Server Development and Pools (`com.net.ch6`, 21 classes, 10 demo scripts, JUnit 5 + AssertJ tests). The protocol classes (`Frame`, `Service`, `Login`, `EventLoop`, `FrameConnection`, `SyncConnection`, `AsyncConnection`, `BufferPool`) and the pools are package-private libraries without a script of their own; the servers, pools and demos (`SyncServer`, `AsyncServer`, `ServerDesigns`, `PoolGrowth`, `PoolSizing`, `SyncPoolDemo`, `BufferPoolDemo`, `Overload`, `AsyncPoolDemo`, `Clients`, `GracefulStop`) are runnable. Tests start real servers on the loopback and take about a minute in all.
- `chapter07-scalability`: Chapter 7 — Network Scalability (`com.net.ch7`, 17 classes, 14 demo scripts, JUnit 5 + AssertJ tests). `Load` (load generator), `Balancer` (TCP load balancer) and `HashRing` are package-private libraries without a script of their own; `Server` is also started as a child process by `ManyConnections` and `LoopScaling`. Tests start real servers and processes on the loopback and take a few minutes in all.
- `chapter08-fairness`: Chapter 8 — Fairness (`com.net.ch8`, 16 classes, 11 demo scripts, JUnit 5 + AssertJ tests). `FairQueue`, `TurnLoop`, `TokenBucket`, `FairServer` and `Puzzle` are package-private libraries without a script of their own; `TurnLoopTest` and `FairServerTest` are runnable programs from the book in `src/main`, not JUnit tests.
- `chapter09-debugging`: Chapter 9 — Debugging and Observing Network Programs (`com.net.ch9`, 21 classes, 24 demo scripts; `HexDump`, `Wiretap`, `FaultProxy` and `SickServer` are package-private libraries without a script of their own; `lazy-shop.sh` is sourced by the `demo-ask-*.sh` scripts; `demo-ask-tcp.sh` and `demo-capture.sh` need Docker; `DumpReader` reads the sample dumps in `src/main/resources` when run without arguments; JUnit 5 + AssertJ tests).
- `chapter10-interop`: Chapter 10 — Network Interoperability (`com.net.ch10`, 23 classes, 23 demo scripts; `order.proto` in `src/main/proto` is compiled by the protobuf Gradle plugin; `demo-protobuf.sh` uses `protoc` if installed, `demo-signed-order.sh` needs OpenSSL 3; the Python programs are in `peers/`, and tests that start them are skipped without `python3`; `Order` is a package-private library without a script of its own; `demo-big-id.sh` needs `node` and `python3`; C sources go in `src/main/c` and are compiled by their script (`demo-padding.sh` needs `cc`), JUnit 5 + AssertJ tests).
- `chapter11-reliable`: Chapter 11 — Reliable Requests (`com.net.ch11`, 22 classes, 13 demo scripts, JUnit 5 + AssertJ tests). `CashDesk`, `LossyLink`, `RememberingDesk`, `OnceDesk`, `Journal`, `Breaker` and `FileDesk` are package-private libraries without a script of their own; `JournalDesk` and `Outbox` are driven by `CrashTest` and `OutboxTest`, which are runnable programs from the book in `src/main`, not JUnit tests.
- `chapter12-security`: Chapter 12 — Network Security with Bouncy Castle (`com.net.ch12`, 35 classes, 17 demo scripts, JUnit 5 + AssertJ tests). `FrameCipher`, `GuardedServer`, `KeyExchange`, `X25519Exchange`, `BcX25519Exchange`, `MlKemExchange`, `BcMlKemExchange`, `HybridExchange`, `Identity`, `Frames`, `Hello`, `KeySchedule`, `Channel`, `Handshake`, `Attacker`, `Trade`, `FileSender` and `FileReceiver` are package-private libraries without a script of their own.
- `appendix`: Appendix A (environment check, `scripts/check-environment.sh`) and Appendix B — a small HTTP server with sockets and with NIO (`com.net.appb`, 6 classes: `HttpRequest`, `HttpResponse`, `FileSite`, `SocketHttpServer`, `NioHttpServer`, `HttpProbes`; 4 scripts; JUnit 5 + AssertJ tests). Package-private protocol classes are shared by both servers; the servers default to ports 8081 (sockets) and 8080 (NIO) and serve a temporary demo page when run without arguments. Appendix "Finding Hangs with Flight Recorder" (`com.net.appd`, 7 classes: `SlowPrices`, `MoodyShop`, `HangReport`, `Watchdog`, `Rescue`, `JfrServer`, `ThreeReads`; 7 scripts and the sourced `jfr-demo-common.sh`; JUnit 5 + AssertJ tests; the book cites line numbers of `MoodyShop` and `Watchdog`, so keep them) and appendix "Reading Thread Dumps with TDA" (no Java; `scripts/demo-tda.sh`, TDA only with `TDA_JAR`). Both use `HungShop` of chapter 9. Recordings hold environment variables: the scripts run Java with an almost empty environment and delete the files.
