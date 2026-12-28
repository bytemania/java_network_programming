#!/usr/bin/env bash
# Runs BufferPoolDemo (Listing ch6-bufferdemo): what a pool of direct buffers saves, and the two
# mistakes it makes possible (old content, giving back twice). Takes about ten seconds, mostly
# for the 100,000 direct allocations that the pool avoids.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== BufferPoolDemo ==="
"$ROOT/gradlew" -p "$ROOT" :chapter06-clientserver:run -q -PmainClass=com.net.ch6.BufferPoolDemo
