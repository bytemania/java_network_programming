#!/usr/bin/env bash
# Runs PoolSizing (Listing ch6-sizing): 400 tasks that compute, wait, or do both, in pools of
# different sizes. Takes about ten seconds. Timings depend on the number and speed of the cores.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== PoolSizing ==="
"$ROOT/gradlew" -p "$ROOT" :chapter06-clientserver:run -q -PmainClass=com.net.ch6.PoolSizing
