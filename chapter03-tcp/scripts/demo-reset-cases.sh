#!/usr/bin/env bash
# Runs ResetCases (Listing ch3-reset): four endings of a connection and how the peer sees them.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

echo "=== ResetCases ==="
java -cp "$CLASSES" com.net.ch3.ResetCases
