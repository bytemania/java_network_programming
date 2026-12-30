#!/usr/bin/env bash
# Runs SerialBytes (Listing ch10-serialbytes): what Java serialization writes for an object with
# two fields, and what one changed byte does. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SerialBytes ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.SerialBytes
