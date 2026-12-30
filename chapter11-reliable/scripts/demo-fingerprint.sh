#!/usr/bin/env bash
# Runs Fingerprint (Listing ch11-fingerprint): joining the fields before hashing loses their
# borders, TupleHash keeps them. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== Fingerprint ==="
"$ROOT/gradlew" -p "$ROOT" :chapter11-reliable:run -q -PmainClass=com.net.ch11.Fingerprint
