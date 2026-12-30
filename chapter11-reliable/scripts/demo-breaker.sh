#!/usr/bin/env bash
# Runs BreakerDemo (Listing ch11-breakerdemo): a circuit breaker while the server is down for
# five seconds. The clock is only a variable, so it takes no time. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== BreakerDemo ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.BreakerDemo
