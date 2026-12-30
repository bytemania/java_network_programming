#!/usr/bin/env bash
# Runs WhoWaits (Listing ch9-whowaits): three threads that wait, and the lines of a thread dump
# that tell for what. Loopback only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

echo "=== WhoWaits ==="
"$ROOT/gradlew" -p "$ROOT" :chapter09-debugging:run -q -PmainClass=com.net.ch9.WhoWaits
