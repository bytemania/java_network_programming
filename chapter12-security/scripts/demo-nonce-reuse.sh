#!/usr/bin/env bash
# Runs NonceReuse (Listing ch12-noncereuse): the same key counts from zero again, and one known
# text reveals the other, without the key. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== NonceReuse ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.NonceReuse
