#!/usr/bin/env bash
# Runs ForceCost (Listing ch11-forcecost): what one payment costs when the journal waits for the
# disk after each 1, 10 or 100 records, or never. The times depend on the disk. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ForceCost (takes about 10 seconds) ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.ForceCost
