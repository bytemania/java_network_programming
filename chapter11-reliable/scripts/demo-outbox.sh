#!/usr/bin/env bash
# Runs OutboxTest (Listing ch11-outboxtest): a sender in its own JVM crashes after a receipt,
# starts again and sends what is left; one payment is refused and put aside. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== OutboxTest ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.OutboxTest
