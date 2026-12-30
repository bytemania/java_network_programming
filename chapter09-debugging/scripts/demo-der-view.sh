#!/usr/bin/env bash
# Runs DerView (Listing ch9-derview): one DER message as a hex dump, then with its structure as
# Bouncy Castle's ASN1Dump prints it. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== DerView ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q -PmainClass=com.net.ch9.DerView
