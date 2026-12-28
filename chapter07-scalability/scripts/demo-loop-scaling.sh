#!/usr/bin/env bash
# Runs LoopScaling (Listing ch7-scaling): answers per second of a server with 1, 2, 4 and 8
# event loops and with virtual threads, without work and with 200 us of work for each message.
# Keeps all processor cores busy for about 50 seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== LoopScaling ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.LoopScaling
