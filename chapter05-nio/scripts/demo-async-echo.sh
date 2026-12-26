#!/usr/bin/env bash
# Runs AsyncEcho (Listing ch5-async): completion handlers, timeouts, ReadPendingException.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter05-nio/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter05-nio:classes -q

echo "=== AsyncEcho ==="
java -cp "$CLASSES" com.net.ch5.AsyncEcho
