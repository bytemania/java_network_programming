#!/usr/bin/env bash
# Runs NagleDelay (Listing ch3-nagle): write-write-read round trips with and without TCP_NODELAY.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

echo "=== NagleDelay ==="
java -cp "$CLASSES" com.net.ch3.NagleDelay
