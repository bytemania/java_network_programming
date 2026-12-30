#!/usr/bin/env bash
# Runs SplitText (Listing ch10-splittext): characters of several bytes cut by reads of three
# bytes, decoded part by part and with one decoder for the whole stream. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SplitText ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.SplitText
