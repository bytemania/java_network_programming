#!/usr/bin/env bash
# Runs Knee (Listing ch7-knee): a server with a pretended database of 8 places, under a load of
# 100 to 1000 messages per second. Its capacity is about 850; watch the answer times there.
# Takes about 45 seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Knee ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.Knee
