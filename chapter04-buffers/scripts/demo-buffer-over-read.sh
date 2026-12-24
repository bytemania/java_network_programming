#!/usr/bin/env bash
# Runs BufferOverRead (Listing ch4-overread): a Heartbleed-style over-read of a pooled buffer, and its fix.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter04-buffers/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:classes -q

echo "=== BufferOverRead ==="
java -cp "$CLASSES" com.net.ch4.BufferOverRead
