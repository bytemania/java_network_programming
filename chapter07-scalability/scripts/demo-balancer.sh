#!/usr/bin/env bash
# Runs BalancerDemo (Listing ch7-balancerdemo): 300 clients, a load balancer and three servers,
# one of them ten times slower; then one server is stopped. Both rules of Balancer are tried:
# taking turns and fewest connections.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== BalancerDemo ==="
"$ROOT/gradlew" -p "$ROOT" :chapter07-scalability:run -q -PmainClass=com.net.ch7.BalancerDemo
