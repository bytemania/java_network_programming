#!/usr/bin/env bash
# Runs ConnectionLog (Listing ch9-connectionlog): three clients, one that finishes, one that falls
# silent and one that resets, and the line the server writes for each. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ConnectionLog ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q -PmainClass=com.net.ch9.ConnectionLog
