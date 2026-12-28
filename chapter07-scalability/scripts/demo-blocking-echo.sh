#!/usr/bin/env bash
# Runs BlockingEcho (Listing ch7-blocking): the echo server with one thread for each connection,
# once with platform threads and once with virtual threads. A client sends five messages that
# carry their own start time; the answer time is the time at which they come back minus that.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== BlockingEcho ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q
