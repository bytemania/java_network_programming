#!/usr/bin/env bash
# Runs Chain (Listing ch11-chain): three services and an impatient customer, without and with a
# deadline in the request. The times vary a little. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Chain ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.Chain
