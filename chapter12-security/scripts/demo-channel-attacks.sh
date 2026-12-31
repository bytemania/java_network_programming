#!/usr/bin/env bash
# Runs ChannelAttacks (Listing ch12-channelattacks): the same trade without an attack and with
# seven of them, each on a new server of the program itself. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ChannelAttacks ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.ChannelAttacks
