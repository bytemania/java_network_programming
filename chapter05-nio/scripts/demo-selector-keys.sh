#!/usr/bin/env bash
# Runs SelectorKeys (Listing ch5-keys): key sets, level triggering, wakeup, kqueue/epoll descriptors.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter05-nio/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter05-nio:classes -q

echo "=== SelectorKeys ==="
java -cp "$CLASSES" com.net.ch5.SelectorKeys
