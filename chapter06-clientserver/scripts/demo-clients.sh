#!/usr/bin/env bash
# Runs Clients (Listing ch6-clients): the same calls in four ways (a new connection for each, the
# blocking pool, the asynchronous pool, one connection), at most 64 at a time. Takes about ten
# seconds; the iteration order is fixed by sorting the names of the four ways.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Clients ==="
"$ROOT/gradlew" -p "$ROOT" :chapter06-clientserver:run -q -PmainClass=com.net.ch6.Clients
