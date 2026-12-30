#!/usr/bin/env bash
# Runs Download (Listing ch11-download): one megabyte over connections that break, from the start
# each time, continuing, and continuing while the file changes. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Download ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.Download
