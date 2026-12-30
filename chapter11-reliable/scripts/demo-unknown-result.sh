#!/usr/bin/env bash
# Runs UnknownResult (Listing ch11-unknown): a lost request and a lost answer look the same to
# the client, but only in one of them the money was taken. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== UnknownResult ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q
