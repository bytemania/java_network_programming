#!/usr/bin/env bash
# Runs HashRingDemo (Listings ch7-ring, ch7-ringdemo): a fifth server is added. How many of
# 100,000 clients change their server, with "hash modulo servers" and with a hash ring of 1, 10
# and 200 points for each server. The key is random, so the numbers differ a little every time.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== HashRingDemo ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.HashRingDemo
