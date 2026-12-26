#!/usr/bin/env bash
# Runs FrameClients (Listings ch5-frames and ch5-clients): 200 honest clients and five
# hostile ones against one FrameServer. Takes about four seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter05-nio/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter05-nio:classes -q

echo "=== FrameClients ==="
java -cp "$CLASSES" com.net.ch5.FrameClients
