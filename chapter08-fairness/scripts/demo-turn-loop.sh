#!/usr/bin/env bash
# Runs TurnLoopTest (Listings ch8-turnloop, ch8-turnlooptest): a polite client asks 100 times
# while a greedy one sends without a pause, to an event loop that reads once per turn and to one
# that reads until the socket is empty. The second result depends on chance.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== TurnLoopTest ==="
"$ROOT/gradlew" -p "$ROOT" :chapter08-fairness:run -q -PmainClass=com.net.ch8.TurnLoopTest
