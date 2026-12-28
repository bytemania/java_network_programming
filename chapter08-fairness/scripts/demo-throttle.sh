#!/usr/bin/env bash
# Runs Throttle (Listing ch8-throttle): a greedy and a polite client, first without a limit and
# then with 2 MB/s for each; the server reads more slowly and refuses nothing. Takes about ten
# seconds, and moves several GB over the loopback in the first half.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Throttle ==="
"$ROOT/gradlew" -p "$ROOT" :chapter08-fairness:run -q -PmainClass=com.net.ch8.Throttle
