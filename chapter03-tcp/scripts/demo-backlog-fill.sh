#!/usr/bin/env bash
# Runs BacklogFill (Listing ch3-backlog) and shows the kernel's listen queue limit.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

echo "=== Kernel cap on the backlog ==="
if [[ "$(uname)" == "Darwin" ]]; then
    sysctl kern.ipc.somaxconn
else
    sysctl net.core.somaxconn
fi

echo
echo "=== BacklogFill ==="
java -cp "$CLASSES" com.net.ch3.BacklogFill
