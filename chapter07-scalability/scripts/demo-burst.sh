#!/usr/bin/env bash
# Runs Burst (Listing ch7-burst): 1000 clients connect at the same moment, first to an accept
# loop that only accepts, then to one that needs 2 ms for each client. Takes about ten seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Burst ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.Burst
