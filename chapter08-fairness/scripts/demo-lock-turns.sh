#!/usr/bin/env bash
# Runs LockTurns (Listing ch8-lockturns): eight threads take the same lock again and again, for
# two seconds with the default lock and for two with a fair one. The longest wait varies a lot.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== LockTurns ==="
"$ROOT/gradlew" -p "$ROOT" :chapter08-fairness:run -q -PmainClass=com.net.ch8.LockTurns
