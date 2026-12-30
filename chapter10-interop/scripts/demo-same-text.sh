#!/usr/bin/env bash
# Runs SameText (Listing ch10-sametext): two spellings of one word, and formatting and lower case
# that depend on the country set on the computer. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SameText ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.SameText
