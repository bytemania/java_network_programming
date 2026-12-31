#!/usr/bin/env bash
# Runs ChannelDemo (Listing ch12-channeldemo): three orders through the encrypted channel, with
# the length and first 16 bytes of each frame as seen on the wire. The bytes differ on each run,
# and the lines of the two directions may come in another order. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ChannelDemo ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.ChannelDemo
