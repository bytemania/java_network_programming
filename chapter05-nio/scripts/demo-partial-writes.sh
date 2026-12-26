#!/usr/bin/env bash
# Runs PartialWrites (Listing ch5-partial): 16 MiB to a slow reader, written in four ways.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter05-nio/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter05-nio:classes -q

echo "=== PartialWrites ==="
java -cp "$CLASSES" com.net.ch5.PartialWrites
