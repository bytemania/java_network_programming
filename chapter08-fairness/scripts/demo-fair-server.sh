#!/usr/bin/env bash
# Runs FairServerTest (Listings ch8-fairserver, ch8-fairservertest): one client with 20 busy
# connections against five clients with one each, with one line for all requests, one line per
# connection and one per client. Takes about 20 seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== FairServerTest ==="
"$ROOT/gradlew" -p "$ROOT" :chapter08-fairness:run -q -PmainClass=com.net.ch8.FairServerTest
