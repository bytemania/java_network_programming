#!/usr/bin/env bash
# Runs ScatterGather (Listing ch5-gather): writev/readv, and three ways to send 200,000 frames.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter05-nio/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter05-nio:classes -q

echo "=== ScatterGather ==="
java -cp "$CLASSES" com.net.ch5.ScatterGather
