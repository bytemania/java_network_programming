#!/usr/bin/env bash
# Runs BufferBasics (Listing ch4-bytebuffer): position/limit/capacity, byte order, hidden buffers.
# Native Memory Tracking must be on for the "native memory" lines, so the JVM is started directly.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter04-buffers/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:classes -q

echo "=== BufferBasics ==="
java -XX:NativeMemoryTracking=summary -cp "$CLASSES" com.net.ch4.BufferBasics
