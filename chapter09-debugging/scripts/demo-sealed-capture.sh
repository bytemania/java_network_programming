#!/usr/bin/env bash
# Runs SealedCapture (Listing ch9-sealedcapture): two records sealed with HPKE to the public key
# of an investigator, opened again, and a missing record noticed. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== SealedCapture ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q -PmainClass=com.net.ch9.SealedCapture
