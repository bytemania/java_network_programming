#!/usr/bin/env bash
# Runs ReusePort (Listing ch7-reuse): four listeners with SO_REUSEPORT on one port, and 1000
# connections. Shows which listener the system gives them to.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ReusePort ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.ReusePort
