#!/usr/bin/env bash
# Runs Numbers (Listing ch10-numbers): the same bytes read with different ideas of what they are.
# No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Numbers ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q
