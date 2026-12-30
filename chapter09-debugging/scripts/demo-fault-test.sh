#!/usr/bin/env bash
# Runs FaultTest (Listing ch9-faulttest): one client with a read timeout of one second, against
# every fault of FaultProxy (Listing ch9-faultproxy). Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== FaultTest ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q -PmainClass=com.net.ch9.FaultTest
