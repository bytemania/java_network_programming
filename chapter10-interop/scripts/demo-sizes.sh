#!/usr/bin/env bash
# Runs Sizes (Listing ch10-sizes): the same orders in five formats, plain and compressed.
# No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Sizes ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.Sizes
