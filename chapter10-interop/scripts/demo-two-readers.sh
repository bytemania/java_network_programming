#!/usr/bin/env bash
# Runs TwoReaders (Listing ch10-tworeaders): a check and a bank that read a repeated field
# differently, and a strict reader that refuses it. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== TwoReaders ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.TwoReaders
