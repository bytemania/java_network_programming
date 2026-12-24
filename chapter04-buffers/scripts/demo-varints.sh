#!/usr/bin/env bash
# Runs Varints (Listing ch4-varints): Protocol Buffers varints and QUIC variable-length integers.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter04-buffers/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:classes -q

echo "=== Varints ==="
java -cp "$CLASSES" com.net.ch4.Varints
