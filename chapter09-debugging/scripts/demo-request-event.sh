#!/usr/bin/env bash
# Runs RequestEvent (Listing ch9-requestevent): two requests recorded as events of our own, and
# read back from the recording. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== RequestEvent ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q -PmainClass=com.net.ch9.RequestEvent
