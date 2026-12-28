#!/usr/bin/env bash
# Runs SyncPoolDemo (Listing ch6-syncpooldemo): the cases that a blocking connection pool has to
# handle: limits, double close, idle connections the server closed, lifetimes, timeouts and users.
# Takes about five seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SyncPoolDemo ==="
"$ROOT/gradlew" -p "$ROOT" :chapter06-clientserver:run -q -PmainClass=com.net.ch6.SyncPoolDemo
