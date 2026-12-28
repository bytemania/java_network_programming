#!/usr/bin/env bash
# Runs Overload (Listing ch6-overload): 200 and 800 requests per second against four workers that
# can answer about 400, once with an unlimited queue and once with 16 places. Takes about 12 s.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Overload ==="
"$ROOT/gradlew" -p "$ROOT" :chapter06-clientserver:run -q -PmainClass=com.net.ch6.Overload
