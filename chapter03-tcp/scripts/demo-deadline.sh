#!/usr/bin/env bash
# Runs Deadline (Listing ch3-deadline): a per-read timeout versus a deadline for the whole message.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

echo "=== Deadline ==="
java -cp "$CLASSES" com.net.ch3.Deadline
