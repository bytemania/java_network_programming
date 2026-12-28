#!/usr/bin/env bash
# Runs PoolGrowth (Listing ch6-growth): how a ThreadPoolExecutor grows, refuses and remembers.
# Takes about a second (one task waits 500 ms for a pool that cannot serve it).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== PoolGrowth ==="
"$ROOT/gradlew" -p "$ROOT" :chapter06-clientserver:run -q -PmainClass=com.net.ch6.PoolGrowth
