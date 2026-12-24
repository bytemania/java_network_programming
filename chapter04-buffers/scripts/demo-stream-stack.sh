#!/usr/bin/env bash
# Runs StreamStack (Listing ch4-streams): how many writes reach the socket through each stream stack.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter04-buffers/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:classes -q

echo "=== StreamStack ==="
java -cp "$CLASSES" com.net.ch4.StreamStack
