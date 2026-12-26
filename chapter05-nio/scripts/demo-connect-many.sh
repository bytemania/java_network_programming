#!/usr/bin/env bash
# Runs ConnectMany (Listing ch5-connect): four connects on one thread under one deadline.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter05-nio/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter05-nio:classes -q

echo "=== ConnectMany ==="
java -cp "$CLASSES" com.net.ch5.ConnectMany
