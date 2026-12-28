#!/usr/bin/env bash
# Runs PortsUsedUp (Listing ch7-ports): a client with only the local ports 40000 to 40099
# connects to a server twice, to a second server, and waits until TIME_WAIT is over.
# Takes about 35 seconds on macOS.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== PortsUsedUp ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.PortsUsedUp
