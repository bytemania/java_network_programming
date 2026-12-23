#!/usr/bin/env bash
# Runs SocketLifecycle (Listing ch3-lifecycle): the state methods of a Socket from creation to close.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

echo "=== SocketLifecycle ==="
java -cp "$CLASSES" com.net.ch3.SocketLifecycle
