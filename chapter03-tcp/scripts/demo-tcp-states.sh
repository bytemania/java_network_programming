#!/usr/bin/env bash
# Runs TcpStates (Listing ch3-states) and, in parallel, watches the connection with netstat/ss.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"
PORT="${1:-7081}"

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

echo "=== TcpStates on 127.0.0.1:$PORT ==="
java -cp "$CLASSES" com.net.ch3.TcpStates "$PORT"
