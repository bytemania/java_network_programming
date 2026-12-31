#!/usr/bin/env bash
# Runs CrossCheck (Listing ch12-crosscheck): key exchanges with the JDK on one side and Bouncy
# Castle on the other, and signatures of the JDK checked by Bouncy Castle. No network.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== CrossCheck ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.CrossCheck
