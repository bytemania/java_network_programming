#!/usr/bin/env bash
# Runs ManyConnections (Listing ch7-many): up to 10,000 open connections to a server with
# platform threads, with virtual threads and with one event loop, each in a process of its own.
# The platform threads end earlier, at the thread limit of one process. Uses a few hundred MiB.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ManyConnections ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.ManyConnections
