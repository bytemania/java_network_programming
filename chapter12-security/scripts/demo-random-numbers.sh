#!/usr/bin/env bash
# Runs RandomNumbers (Listing ch12-random): the same generator with a fixed seed, which repeats,
# and with a real one, which does not. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== RandomNumbers ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.RandomNumbers
