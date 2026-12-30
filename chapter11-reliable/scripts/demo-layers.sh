#!/usr/bin/env bash
# Runs Layers (Listing ch11-layers): how many requests reach a broken database when each layer
# tries three times. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Layers ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.Layers
