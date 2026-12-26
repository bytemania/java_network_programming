#!/usr/bin/env bash
# Runs NioEchoServer (Listing ch5-echo): 1000 clients, 100,000 bytes each, one server thread.
# Usage: demo-nio-echo-server.sh [clients [bytes]]
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter05-nio/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter05-nio:classes -q

echo "=== NioEchoServer ==="
java -cp "$CLASSES" com.net.ch5.NioEchoServer "$@"
