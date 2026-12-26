#!/usr/bin/env bash
# Runs VirtualFrameServer (Listing ch5-vt): FrameServer's protocol with one virtual thread
# per client, attacked by the clients of FrameClients. Takes about four seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter05-nio/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter05-nio:classes -q

echo "=== VirtualFrameServer ==="
java -cp "$CLASSES" com.net.ch5.VirtualFrameServer
