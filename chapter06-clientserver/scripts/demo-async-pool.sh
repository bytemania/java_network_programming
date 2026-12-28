#!/usr/bin/env bash
# Runs AsyncPoolDemo (Listing ch6-asyncpooldemo): 400 calls on eight connections, a pool whose
# borrowers give up, answers that overtake each other, and the thread that runs a callback.
# Takes about three seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== AsyncPoolDemo ==="
"$ROOT/gradlew" -p "$ROOT" :chapter06-clientserver:run -q -PmainClass=com.net.ch6.AsyncPoolDemo
