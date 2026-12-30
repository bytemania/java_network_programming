#!/usr/bin/env bash
# Runs TextBytes (Listing ch10-textbytes): how long four texts are, in characters, in code points
# and in the bytes of three charsets. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== TextBytes ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.TextBytes
