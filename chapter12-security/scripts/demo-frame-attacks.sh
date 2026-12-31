#!/usr/bin/env bash
# Runs FrameAttacks (Listing ch12-frameattacks): frames changed, repeated, exchanged, removed and
# cut off; what the receiver notices. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== FrameAttacks ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.FrameAttacks
