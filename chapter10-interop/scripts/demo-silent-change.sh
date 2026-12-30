#!/usr/bin/env bash
# Runs SilentChange (Listing ch10-silentchange): a new byte in the middle of a message, and an
# old reader that reads nonsense without any error. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SilentChange ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.SilentChange
