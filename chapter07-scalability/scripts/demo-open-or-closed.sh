#!/usr/bin/env bash
# Runs OpenOrClosed (Listing ch7-open): one server with a pause of 500 ms, measured by a client
# that waits for each answer and by a client that keeps to its plan. Takes about seven seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== OpenOrClosed ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.OpenOrClosed
