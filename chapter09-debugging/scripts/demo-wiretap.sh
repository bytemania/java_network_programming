#!/usr/bin/env bash
# Runs WiretapDemo (Listing ch9-wiretapdemo): a client with a mistake talks to its server through
# Wiretap (Listing ch9-wiretap), which prints every byte. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== WiretapDemo ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q -PmainClass=com.net.ch9.WiretapDemo
