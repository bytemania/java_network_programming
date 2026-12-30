#!/usr/bin/env bash
# Runs SameTime (Listing ch11-sametime): the bank is slow and the client asks again while the
# first try still works. RememberingDesk takes the money several times, OnceDesk once. The number
# of tries depends on the timing. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SameTime ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.SameTime
