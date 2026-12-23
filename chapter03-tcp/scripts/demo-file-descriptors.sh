#!/usr/bin/env bash
# Runs FileDescriptors (Listing ch3-fd) with a limit of 256 descriptors, so that it runs out of them.
# -XX:-MaxFDLimit keeps the JVM from raising the soft limit to the hard limit.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CLASSES="$ROOT/chapter03-tcp/build/classes/java/main"

"$ROOT/gradlew" -p "$ROOT" :chapter03-tcp:classes -q

echo "=== Descriptor limits of this shell ==="
echo "soft: $(ulimit -Sn)  hard: $(ulimit -Hn)"

echo
echo "=== FileDescriptors with ulimit -n 256 ==="
# A subshell keeps the lowered limit away from the rest of the script
( ulimit -n 256 && java -XX:-MaxFDLimit -cp "$CLASSES" com.net.ch3.FileDescriptors 1000 )
