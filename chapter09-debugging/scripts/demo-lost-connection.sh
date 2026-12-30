#!/usr/bin/env bash
# Runs LostConnection (Listing ch9-lostconnection): silence, close, reset, broken pipe and our own
# close, each on a fresh connection over the loopback.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== LostConnection ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q -PmainClass=com.net.ch9.LostConnection
