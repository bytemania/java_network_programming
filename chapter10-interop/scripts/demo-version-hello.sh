#!/usr/bin/env bash
# Runs VersionHello (Listing ch10-versionhello): the highest version that client and server both
# know, and a downgrade by an attacker. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== VersionHello ==="
"$ROOT/gradlew" -p "$ROOT" :chapter10-interop:run -q -PmainClass=com.net.ch10.VersionHello
