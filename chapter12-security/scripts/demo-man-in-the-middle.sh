#!/usr/bin/env bash
# Runs ManInTheMiddle (Listing ch12-mitm): a key exchange without identities; the one in the
# middle reads and changes the message and no tag fails. All in one program; no network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ManInTheMiddle ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.ManInTheMiddle
