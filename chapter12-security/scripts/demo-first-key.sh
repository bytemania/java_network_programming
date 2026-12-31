#!/usr/bin/env bash
# Runs FirstKey (Listing ch12-firstkey): two sides exchange only public keys and calculate the
# same secret. The keys are new, so each run prints another value. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== FirstKey ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.FirstKey
