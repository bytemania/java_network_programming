#!/usr/bin/env bash
# Runs CompareDesigns (Listing ch7-compare): one event loop, four loops, platform threads and
# virtual threads under 10,000 messages per second on 500 connections, first without and then
# with one slow message in 1000. Takes about 45 seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== CompareDesigns ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.CompareDesigns
