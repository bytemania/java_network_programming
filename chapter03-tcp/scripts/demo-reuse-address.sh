#!/usr/bin/env bash
# Runs ReuseAddress (Listing ch3-reuse): a bind blocked by TIME_WAIT, SO_REUSEADDR and SO_REUSEPORT.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

echo "=== ReuseAddress ==="
java -cp "$CLASSES" com.net.ch3.ReuseAddress
