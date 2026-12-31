#!/usr/bin/env bash
# Runs LengthLeak (Listing ch12-lengthleak): the length of an encrypted frame tells which page
# was read, unless the pages are padded. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== LengthLeak ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q
