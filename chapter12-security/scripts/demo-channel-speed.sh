#!/usr/bin/env bash
# Runs ChannelSpeed (Listing ch12-channelspeed): 400 MB over the loopback through a plain socket,
# a channel with X25519 and Ed25519, and one with the hybrid exchange and ML-DSA-65; eight times,
# the last three are printed. The numbers depend on the computer. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== ChannelSpeed (takes about 20 seconds) ==="
"$ROOT/gradlew" -p "$ROOT" :chapter12-security:run -q -PmainClass=com.net.ch12.ChannelSpeed
