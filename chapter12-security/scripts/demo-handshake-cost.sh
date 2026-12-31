#!/usr/bin/env bash
# Runs HandshakeCost (Listing ch12-cost): the bytes and the time of the handshake with three
# combinations of key exchange and signature, 400 handshakes each, four times; the last pass is
# printed. The times depend on the computer. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== HandshakeCost (takes some seconds) ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.HandshakeCost
