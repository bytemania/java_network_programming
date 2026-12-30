#!/usr/bin/env bash
# Runs SafeLog (Listing ch9-safelog): a name with a line break forges a log line, and the same
# name cleaned does not. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SafeLog ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q -PmainClass=com.net.ch9.SafeLog
