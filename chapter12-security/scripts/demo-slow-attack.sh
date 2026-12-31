#!/usr/bin/env bash
# Runs SlowAttack (Listing ch12-slowattack): twenty slow connections take all the places of
# GuardedServer, with and without its alarm clock. It only attacks its own server. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SlowAttack (takes about 10 seconds) ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.SlowAttack
