#!/usr/bin/env bash
# Runs Storm (Listing ch11-storm): many impatient clients over a bad link, twenty runs for each
# desk, and one rule at the end. The cents taken depend on the timing. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Storm ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.Storm
