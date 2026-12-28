#!/usr/bin/env bash
# Runs GracefulStop (Listing ch6-graceful): the blocking and the asynchronous server are stopped
# under load (50 short requests, one long one), and a third time without waiting. Takes about
# six seconds.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== GracefulStop ==="
"$ROOT/gradlew" -p "$ROOT" :chapter06-clientserver:run -q -PmainClass=com.net.ch6.GracefulStop
