#!/usr/bin/env bash
# Runs Fields (Listing ch10-fields): old and new readers, a field that may be skipped, one that
# must be known, and a message cut off. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Fields ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.Fields
