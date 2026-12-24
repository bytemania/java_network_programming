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

Chapter 1 programs use the loopback address only.

A JDK 25 must be installed locally. Licence: MIT.
