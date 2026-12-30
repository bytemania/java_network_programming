#!/usr/bin/env bash
# Runs SerialBomb (Listing ch10-serialbomb): a message of 1.5 KB that keeps one processor busy
# for seconds, and a filter that refuses it. It only reads its own bytes. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SerialBomb (takes a few seconds) ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.SerialBomb
