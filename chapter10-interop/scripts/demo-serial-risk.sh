#!/usr/bin/env bash
# Runs SerialRisk (Listing ch10-serialrisk): the code of a harmless foreign class runs before the
# cast, and a serialization filter stops it. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SerialRisk ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.SerialRisk
