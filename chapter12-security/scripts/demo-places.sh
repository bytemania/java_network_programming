#!/usr/bin/env bash
# Runs Places (Listing ch12-places): an attacker with many addresses of one network, with and
# without a small number of places for each client. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Places ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.Places
