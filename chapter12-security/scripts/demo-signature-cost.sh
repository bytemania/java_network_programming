#!/usr/bin/env bash
# Runs SignatureCost (Listing ch12-sigcost): the time of one signature and one check with
# Ed25519 and ML-DSA-65, each with the JDK and with Bouncy Castle. The times depend on the
# computer. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SignatureCost (takes some seconds) ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.SignatureCost
