#!/usr/bin/env bash
# Runs WrongCharset (Listing ch10-wrongcharset): right bytes read with the wrong table, what is
# only strange and what is lost, and a strict decoder. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== WrongCharset ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.WrongCharset
