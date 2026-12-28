#!/usr/bin/env bash
# Runs Deficit (Listing ch8-deficit): three clients with messages of 1500, 500 and 100 bytes,
# served by messages, by bytes (deficit round robin) and with a weight of 2 for the third.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Deficit ==="
"$ROOT/gradlew" -p "$ROOT" :chapter08-fairness:run -q -PmainClass=com.net.ch8.Deficit
