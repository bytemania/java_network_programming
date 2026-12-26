#!/usr/bin/env bash
# Runs NonBlockingIo (Listing ch5-basics): what accept, read and write return when they cannot work now.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter05-nio/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter05-nio:classes -q

echo "=== NonBlockingIo ==="
java -cp "$CLASSES" com.net.ch5.NonBlockingIo
