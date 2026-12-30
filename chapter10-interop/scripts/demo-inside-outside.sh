#!/usr/bin/env bash
# Runs InsideOutside (Listing ch10-insideoutside): one tea cup inside a String, as UTF-16, and on
# the wire, as UTF-8. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== InsideOutside ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.InsideOutside
