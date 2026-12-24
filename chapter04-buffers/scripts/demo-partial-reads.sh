#!/usr/bin/env bash
# Runs PartialReads (Listing ch4-partial): read, readNBytes and readFully against split writes.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter04-buffers/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:classes -q

echo "=== PartialReads ==="
java -cp "$CLASSES" com.net.ch4.PartialReads
