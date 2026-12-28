#!/usr/bin/env bash
# Runs RetryStorm (Listing ch7-retry): a simulation of 1000 clients that try again, with
# exponential backoff and with full jitter. No network; the numbers are the same every time.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== RetryStorm ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.RetryStorm
