# Java Network Programming study

Code for the book *Java Network Programming* (volume 2 of 3; volume 1 is [java-security-study](https://github.com/bytemania/java-security-study)). Java 25, Gradle 9 (Kotlin DSL), Bouncy Castle 1.87 (`bcprov`, `bcpkix`, `bcutil`, `bctls`, `bcpg`, `bcjmail`), JUnit 5, AssertJ.

Notes (LaTeX): `../tex/java_network_programming`. One module is added per chapter as it is finished.

## Layout

    settings.gradle.kts          lists the modules and includes build-logic
    gradle/libs.versions.toml    all versions
    build-logic/                 convention plugin `study.java-conventions`
    chapter01-network/           Chapter 1: Getting Started (package com.net.ch1)
      scripts/                   shell demos for netcat, lsof/netstat, concurrency, and limits
    chapter02-addressing/        Chapter 2: Network Addressing (package com.net.ch2)
      scripts/                   shell demos for dual-stack bind, resolver cache TTL, and ephemeral ports
    chapter03-tcp/               Chapter 3: TCP Sockets in Depth (package com.net.ch3)
      scripts/                   shell demos for tcpdump decoding, TCP states, timeouts, options and heartbeats
    chapter04-buffers/           Chapter 4: Buffers, Streams and Framing (package com.net.ch4)
    chapter05-nio/               Chapter 5: NIO Support for Networking (package com.net.ch5)
    chapter06-clientserver/      Chapter 6: Client/Server Development and Pools (package com.net.ch6)
    chapter07-scalability/       Chapter 7: Network Scalability (package com.net.ch7)
    chapter08-fairness/          Chapter 8: Fairness (package com.net.ch8)
    chapter09-debugging/         Chapter 9: Debugging and Observing Network Programs (package com.net.ch9)
    chapter10-interop/           Chapter 10: Network Interoperability (package com.net.ch10)
    chapter11-reliable/          Chapter 11: Reliable Requests (package com.net.ch11)
    chapter12-security/          Chapter 12: Network Security with Bouncy Castle (package com.net.ch12)
    appendix/                    Appendix A: environment check (script); Appendix B: a small HTTP server with sockets and with NIO (package com.net.appb); Flight Recorder (package com.net.appd)
      scripts/                   shell demos for kernel buffers and the receive window

## Commands

    ./gradlew build                                    # compile and test everything
    ./gradlew :chapter01-network:run                   # BcProviderCheck

All Chapter 1 programs have sensible defaults (loopback `127.0.0.1`, port `7070`) so they can be run directly from the IDE or terminal without arguments, or with explicit arguments:

    java chapter01-network/src/main/java/com/net/ch1/EchoServer.java
    java chapter01-network/src/main/java/com/net/ch1/EchoClient.java

Shell demos:

    ./chapter01-network/scripts/demo-echo-and-netcat.sh
    ./chapter01-network/scripts/demo-watch-sockets.sh
    ./chapter01-network/scripts/demo-two-clients.sh
    ./chapter01-network/scripts/demo-hardened.sh
    ./chapter02-addressing/scripts/demo-bind-families.sh
    ./chapter02-addressing/scripts/demo-resolver-cache.sh
    ./chapter02-addressing/scripts/demo-ephemeral-ports.sh
    ./chapter03-tcp/scripts/demo-tcp-segment.sh
    ./chapter03-tcp/scripts/demo-tcp-states.sh
    ./chapter03-tcp/scripts/demo-reset-cases.sh
    ./chapter03-tcp/scripts/demo-socket-lifecycle.sh
    ./chapter03-tcp/scripts/demo-backlog-fill.sh
    ./chapter03-tcp/scripts/demo-deadline.sh
    ./chapter03-tcp/scripts/demo-socket-defaults.sh
    ./chapter03-tcp/scripts/demo-nagle-delay.sh
    ./chapter03-tcp/scripts/demo-keepalive-heartbeat.sh
    ./chapter03-tcp/scripts/demo-file-descriptors.sh
    ./chapter03-tcp/scripts/demo-heartbeat-server.sh
    ./chapter03-tcp/scripts/demo-heartbeat-client.sh
    ./chapter03-tcp/scripts/demo-syn-cookies.sh
    ./chapter03-tcp/scripts/demo-reuse-address.sh
    ./chapter04-buffers/scripts/demo-window-fill.sh
    ./chapter04-buffers/scripts/demo-write-deadline.sh
    ./chapter04-buffers/scripts/demo-stream-stack.sh
    ./chapter04-buffers/scripts/demo-partial-reads.sh
    ./chapter04-buffers/scripts/demo-line-framing.sh
    ./chapter04-buffers/scripts/demo-length-framing.sh
    ./chapter04-buffers/scripts/demo-varints.sh
    ./chapter04-buffers/scripts/demo-frame-decoder.sh
    ./chapter04-buffers/scripts/demo-buffer-over-read.sh
    ./chapter04-buffers/scripts/demo-zero-copy.sh
    ./chapter04-buffers/scripts/demo-buffer-basics.sh
    ./chapter04-buffers/scripts/demo-der-framing.sh
    ./chapter05-nio/scripts/demo-non-blocking-io.sh
    ./chapter05-nio/scripts/demo-connect-many.sh
    ./chapter05-nio/scripts/demo-selector-keys.sh
    ./chapter05-nio/scripts/demo-nio-echo-server.sh
    ./chapter05-nio/scripts/demo-partial-writes.sh
    ./chapter05-nio/scripts/demo-frame-clients.sh
    ./chapter05-nio/scripts/demo-login-server.sh
    ./chapter05-nio/scripts/demo-scatter-gather.sh
    ./chapter05-nio/scripts/demo-async-echo.sh
    ./chapter05-nio/scripts/demo-byte-orders.sh
    ./chapter05-nio/scripts/demo-virtual-frame-server.sh
    ./chapter06-clientserver/scripts/demo-server-designs.sh
    ./chapter06-clientserver/scripts/demo-pool-growth.sh
    ./chapter06-clientserver/scripts/demo-pool-sizing.sh
    ./chapter06-clientserver/scripts/demo-sync-pool.sh
    ./chapter06-clientserver/scripts/demo-buffer-pool.sh
    ./chapter06-clientserver/scripts/demo-async-server.sh
    ./chapter06-clientserver/scripts/demo-overload.sh
    ./chapter06-clientserver/scripts/demo-async-pool.sh
    ./chapter06-clientserver/scripts/demo-clients.sh
    ./chapter06-clientserver/scripts/demo-graceful-stop.sh
    ./chapter07-scalability/scripts/demo-blocking-echo.sh
    ./chapter07-scalability/scripts/demo-loop-echo.sh
    ./chapter07-scalability/scripts/demo-server.sh
    ./chapter07-scalability/scripts/demo-many-connections.sh
    ./chapter07-scalability/scripts/demo-open-or-closed.sh
    ./chapter07-scalability/scripts/demo-knee.sh
    ./chapter07-scalability/scripts/demo-compare-designs.sh
    ./chapter07-scalability/scripts/demo-loop-scaling.sh
    ./chapter07-scalability/scripts/demo-reuse-port.sh
    ./chapter07-scalability/scripts/demo-burst.sh
    ./chapter07-scalability/scripts/demo-ports-used-up.sh
    ./chapter07-scalability/scripts/demo-balancer.sh
    ./chapter07-scalability/scripts/demo-hash-ring.sh
    ./chapter07-scalability/scripts/demo-retry-storm.sh
    ./chapter08-fairness/scripts/demo-shares.sh
    ./chapter08-fairness/scripts/demo-one-greedy.sh
    ./chapter08-fairness/scripts/demo-deficit.sh
    ./chapter08-fairness/scripts/demo-turn-loop.sh
    ./chapter08-fairness/scripts/demo-bucket.sh
    ./chapter08-fairness/scripts/demo-throttle.sh
    ./chapter08-fairness/scripts/demo-lock-turns.sh
    ./chapter08-fairness/scripts/demo-tcp-shares.sh
    ./chapter08-fairness/scripts/demo-fair-server.sh
    ./chapter08-fairness/scripts/demo-client-key.sh
    ./chapter08-fairness/scripts/demo-puzzle.sh
    ./chapter09-debugging/scripts/demo-no-connection.sh
    ./chapter09-debugging/scripts/demo-lost-connection.sh
    ./chapter09-debugging/scripts/demo-error-text.sh
    ./chapter09-debugging/scripts/demo-kernel-view.sh
    ./chapter09-debugging/scripts/demo-ask-reach.sh
    ./chapter09-debugging/scripts/demo-ask-listen.sh
    ./chapter09-debugging/scripts/demo-ask-process.sh
    ./chapter09-debugging/scripts/demo-ask-queues.sh
    ./chapter09-debugging/scripts/demo-ask-states.sh
    ./chapter09-debugging/scripts/demo-ask-tcp.sh
    ./chapter09-debugging/scripts/demo-wiretap.sh
    ./chapter09-debugging/scripts/demo-der-view.sh
    ./chapter09-debugging/scripts/demo-fault-test.sh
    ./chapter09-debugging/scripts/demo-who-waits.sh
    ./chapter09-debugging/scripts/demo-slow-reads.sh
    ./chapter09-debugging/scripts/demo-hung-shop.sh
    ./chapter09-debugging/scripts/demo-dump-reader.sh
    ./chapter09-debugging/scripts/demo-connection-log.sh
    ./chapter09-debugging/scripts/demo-investigation.sh
    ./chapter09-debugging/scripts/demo-safe-log.sh
    ./chapter09-debugging/scripts/demo-sealed-capture.sh
    ./chapter09-debugging/scripts/demo-request-event.sh
    ./chapter09-debugging/scripts/demo-jcmd.sh
    ./chapter09-debugging/scripts/demo-capture.sh
    ./chapter10-interop/scripts/demo-numbers.sh
    ./chapter10-interop/scripts/demo-big-id.sh
    ./chapter10-interop/scripts/demo-padding.sh
    ./chapter10-interop/scripts/demo-text-bytes.sh
    ./chapter10-interop/scripts/demo-wrong-charset.sh
    ./chapter10-interop/scripts/demo-split-text.sh
    ./chapter10-interop/scripts/demo-inside-outside.sh
    ./chapter10-interop/scripts/demo-modified-utf8.sh
    ./chapter10-interop/scripts/demo-same-text.sh
    ./chapter10-interop/scripts/demo-line-shop.sh
    ./chapter10-interop/scripts/demo-number-text.sh
    ./chapter10-interop/scripts/demo-binary-shop.sh
    ./chapter10-interop/scripts/demo-cross-test.sh
    ./chapter10-interop/scripts/demo-sizes.sh
    ./chapter10-interop/scripts/demo-protobuf.sh
    ./chapter10-interop/scripts/demo-signed-order.sh
    ./chapter10-interop/scripts/demo-silent-change.sh
    ./chapter10-interop/scripts/demo-fields.sh
    ./chapter10-interop/scripts/demo-version-hello.sh
    ./chapter10-interop/scripts/demo-serial-bytes.sh
    ./chapter10-interop/scripts/demo-serial-risk.sh
    ./chapter10-interop/scripts/demo-serial-bomb.sh
    ./chapter10-interop/scripts/demo-two-readers.sh
    ./chapter11-reliable/scripts/demo-unknown-result.sh
    ./chapter11-reliable/scripts/demo-three-ways.sh
    ./chapter11-reliable/scripts/demo-fingerprint.sh
    ./chapter11-reliable/scripts/demo-same-time.sh
    ./chapter11-reliable/scripts/demo-crash-test.sh
    ./chapter11-reliable/scripts/demo-force-cost.sh
    ./chapter11-reliable/scripts/demo-outbox.sh
    ./chapter11-reliable/scripts/demo-chain.sh
    ./chapter11-reliable/scripts/demo-layers.sh
    ./chapter11-reliable/scripts/demo-retry-budget.sh
    ./chapter11-reliable/scripts/demo-breaker.sh
    ./chapter11-reliable/scripts/demo-download.sh
    ./chapter11-reliable/scripts/demo-storm.sh
    ./chapter12-security/scripts/demo-length-leak.sh
    ./chapter12-security/scripts/demo-timing-leak.sh
    ./chapter12-security/scripts/demo-slow-attack.sh
    ./chapter12-security/scripts/demo-places.sh
    ./chapter12-security/scripts/demo-nonce-reuse.sh
    ./chapter12-security/scripts/demo-frame-attacks.sh
    ./chapter12-security/scripts/demo-first-key.sh
    ./chapter12-security/scripts/demo-man-in-the-middle.sh
    ./chapter12-security/scripts/demo-random-numbers.sh
    ./chapter12-security/scripts/demo-channel.sh
    ./chapter12-security/scripts/demo-channel-attacks.sh
    ./chapter12-security/scripts/demo-file-transfer.sh
    ./chapter12-security/scripts/demo-channel-speed.sh
    ./chapter12-security/scripts/demo-handshake-cost.sh
    ./chapter12-security/scripts/demo-signature-cost.sh
    ./chapter12-security/scripts/demo-test-vectors.sh
    ./chapter12-security/scripts/demo-cross-check.sh
    ./appendix/scripts/check-environment.sh
    ./appendix/scripts/demo-hang-report.sh
    ./appendix/scripts/demo-hang-forever.sh
    ./appendix/scripts/demo-watchdog.sh
    ./appendix/scripts/demo-rescue.sh
    ./appendix/scripts/demo-jfr-security.sh
    ./appendix/scripts/demo-jfr-server.sh
    ./appendix/scripts/demo-three-reads.sh
    ./appendix/scripts/demo-tda.sh
    ./appendix/scripts/demo-socket-http-server.sh
    ./appendix/scripts/demo-nio-http-server.sh
    ./appendix/scripts/demo-http-probes.sh

Chapter 1 programs use the loopback address only.

A JDK 25 must be installed locally. Licence: MIT.
