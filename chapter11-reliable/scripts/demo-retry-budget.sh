#!/usr/bin/env bash
# Runs RetryBudget (Listing ch11-budget): the load on a server with three tries, without and with
# a budget for retries. A simulation with a fixed seed; no network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== RetryBudget ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.RetryBudget
