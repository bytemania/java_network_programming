#!/usr/bin/env bash
# Runs WriteDeadline (Listing ch4-deadline): a server stops writing 64 MiB to a client that never reads.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter04-buffers/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:classes -q

echo "=== WriteDeadline (2 s) ==="
java -cp "$CLASSES" com.net.ch4.WriteDeadline 2
