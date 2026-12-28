#!/usr/bin/env bash
# Runs TcpShares (Listing ch8-tcpshares): a simulation of additive increase and multiplicative
# decrease, first with two connections, then with four of client A against one of client B.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== TcpShares ==="
"$ROOT/gradlew" -p "$ROOT" :chapter08-fairness:run -q -PmainClass=com.net.ch8.TcpShares
