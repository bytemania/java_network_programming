#!/usr/bin/env bash
# Runs CrashTest (Listing ch11-crashtest): a desk in its own JVM crashes before, during and after
# writing a payment; the next desk gets the same number. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== CrashTest ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.CrashTest
