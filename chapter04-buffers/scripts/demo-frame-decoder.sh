#!/usr/bin/env bash
# Runs FrameDecoder (Listing ch4-decoder): 2000 length-prefixed frames decoded from reads of random size.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter04-buffers/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:classes -q

echo "=== FrameDecoder ==="
java -cp "$CLASSES" com.net.ch4.FrameDecoder
