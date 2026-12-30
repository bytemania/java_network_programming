#!/usr/bin/env bash
# Runs ThreeWays (Listing ch11-threeways): 500 payments over a link that loses messages, with one
# try, with retries, and with retries and a desk that remembers. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ThreeWays ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.ThreeWays
