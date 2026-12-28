#!/usr/bin/env bash
# Runs LoopEcho (Listing ch7-loop): the echo server with a fixed number of event loops. Four
# clients connect one after the other to a server with two loops; the loops take turns.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== LoopEcho ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.LoopEcho
