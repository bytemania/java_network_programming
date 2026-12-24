#!/usr/bin/env bash
# Runs ZeroCopy (Listing ch4-zerocopy): sends a file three ways over loopback and measures time and CPU.
# Usage: demo-zero-copy.sh [size-in-MiB]   (default 512; needs that much free disk space in $TMPDIR)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter04-buffers/build/classes/java/main"
SIZE_MIB="${1:-512}"

"$ROOT/gradlew" -p "$ROOT" :chapter04-buffers:classes -q

echo "=== ZeroCopy ($SIZE_MIB MiB file) ==="
java -cp "$CLASSES" com.net.ch4.ZeroCopy "$SIZE_MIB"
