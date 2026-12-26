#!/usr/bin/env bash
# Runs ByteOrders (Listing ch5-order): big- and little-endian, and a disagreement on the wire.
# Bouncy Castle (Pack) is on the Gradle runtime classpath, so the class runs through the run task.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ByteOrders ==="
"$ROOT/gradlew" -p "$ROOT" :chapter05-nio:run -q -PmainClass=com.net.ch5.ByteOrders
